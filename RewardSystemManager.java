```java
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RewardSystemManager {

    private DatabaseReference mDatabase;

    public RewardSystemManager() {
        mDatabase = FirebaseDatabase.getInstance().getReference();
    }

    /**
     * User အသစ် Register လုပ်သောအခါ ခေါ်ဆိုရမည့် Function
     * @param userId Firebase Authentication မှ ရရှိသော User ID
     * @param email User ၏ Email
     * @param inviteCode User ကို ဖိတ်ခေါ်ခဲ့သောသူ၏ Invite Code (ရှိပါက)
     * @param deviceId User ၏ Device ID
     * @param ipAddress User ၏ IP Address
     */
    public void registerUser(String userId, String email, String inviteCode, String deviceId, String ipAddress) {
        // Generate a unique invite code for the new user
        String newUserInviteCode = generateUniqueInviteCode();

        User newUser = new User(email, 0, newUserInviteCode, null, 0, System.currentTimeMillis(), 0);

        // Save new user to Firebase
        mDatabase.child("users").child(userId).setValue(newUser)
                .addOnSuccessListener(aVoid -> {
                    System.out.println("User " + userId + " registered successfully.");
                    // If an invite code was provided, process the invitation
                    if (inviteCode != null && !inviteCode.isEmpty()) {
                        processInvitation(userId, inviteCode, deviceId, ipAddress);
                    }
                })
                .addOnFailureListener(e -> System.err.println("Error registering user: " + e.getMessage()));
    }

    /**
     * ဖိတ်ခေါ်မှုများကို စစ်ဆေးပြီး Points များ ပေးအပ်ခြင်း
     * @param invitedUserId ဖိတ်ခေါ်ခံရသူ၏ User ID
     * @param inviterInviteCode ဖိတ်ခေါ်သူ၏ Invite Code
     * @param invitedDeviceId ဖိတ်ခေါ်ခံရသူ၏ Device ID
     * @param invitedIpAddress ဖိတ်ခေါ်ခံရသူ၏ IP Address
     */
    private void processInvitation(String invitedUserId, String inviterInviteCode, String invitedDeviceId, String invitedIpAddress) {
        mDatabase.child("users").orderByChild("inviteCode").equalTo(inviterInviteCode)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        if (dataSnapshot.exists()) {
                            for (DataSnapshot userSnapshot : dataSnapshot.getChildren()) {
                                String inviterId = userSnapshot.getKey();
                                if (inviterId != null && !inviterId.equals(invitedUserId)) { // Make sure user doesn't invite themselves
                                    // Check for same device/IP to prevent fraud
                                    checkSameDeviceAndIP(inviterId, invitedDeviceId, invitedIpAddress, new SameDeviceIPCheckCallback() {
                                        @Override
                                        public void onResult(boolean isSameDeviceOrIP) {
                                            if (!isSameDeviceOrIP) {
                                                // Update invitedBy for the new user
                                                mDatabase.child("users").child(invitedUserId).child("invitedBy").setValue(inviterId);

                                                // Add invite record
                                                String inviteId = mDatabase.child("invites").push().getKey();
                                                if (inviteId != null) {
                                                    Invite invite = new Invite(inviterId, invitedUserId, "registered", System.currentTimeMillis(), invitedDeviceId, invitedIpAddress);
                                                    mDatabase.child("invites").child(inviteId).setValue(invite);

                                                    // Give inviter 5 points
                                                    addPoints(inviterId, 5, "invite_reward", "Invited a new user");

                                                    // Update inviter's invitedUsersCount and check for bonus
                                                    updateInviterCountAndBonus(inviterId);
                                                }
                                            } else {
                                                System.out.println("Fraud detected: Same device or IP for inviter " + inviterId + " and invited user " + invitedUserId);
                                                // Optionally, mark the invite as fraudulent or take other actions
                                            }
                                        }
                                    });
                                    return;
                                }
                            }
                        } else {
                            System.out.println("Invalid invite code: " + inviterInviteCode);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        System.err.println("Error processing invitation: " + databaseError.getMessage());
                    }
                });
    }

    /**
     * Points များကို User ၏ Account ထဲသို့ ထည့်သွင်းခြင်း
     * @param userId Points ထည့်သွင်းမည့် User ID
     * @param pointsToAdd ထည့်သွင်းမည့် Points အရေအတွက်
     * @param type Transaction အမျိုးအစား (e.g., "daily_login", "invite_reward")
     * @param description Transaction အကြောင်းအရာ
     */
    public void addPoints(String userId, int pointsToAdd, String type, String description) {
        mDatabase.child("users").child(userId).child("currentPoints").runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData mutableData) {
                Integer currentPoints = mutableData.getValue(Integer.class);
                if (currentPoints == null) {
                    mutableData.setValue(pointsToAdd);
                } else {
                    mutableData.setValue(currentPoints + pointsToAdd);
                }
                return Transaction.success(mutableData);
            }

            @Override
            public void onComplete(DatabaseError databaseError, boolean committed, DataSnapshot dataSnapshot) {
                if (committed) {
                    System.out.println("Points added to user " + userId + ": " + pointsToAdd);
                    // Record the transaction
                    recordTransaction(userId, type, pointsToAdd, description, null);
                } else {
                    System.err.println("Error adding points to user " + userId + ": " + databaseError.getMessage());
                }
            }
        });
    }

    /**
     * Inviter ၏ ဖိတ်ခေါ်ထားသော User အရေအတွက်ကို Update လုပ်ပြီး Bonus Points ပေးသင့်မပေးသင့် စစ်ဆေးခြင်း
     * @param inviterId ဖိတ်ခေါ်သူ၏ User ID
     */
    private void updateInviterCountAndBonus(String inviterId) {
        mDatabase.child("users").child(inviterId).runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData mutableData) {
                User inviter = mutableData.getValue(User.class);
                if (inviter == null) {
                    return Transaction.abort();
                }

                int currentCount = inviter.getInvitedUsersCount();
                inviter.setInvitedUsersCount(currentCount + 1);

                // Check for 10 invites bonus
                if (inviter.getInvitedUsersCount() == 10) {
                    // Add 50 bonus points
                    addPoints(inviterId, 50, "invite_bonus", "Bonus for 10 invites");
                }
                // Check for 20 invites bonus
                if (inviter.getInvitedUsersCount() == 20) {
                    addPoints(inviterId, 200, "invite_bonus", "Bonus for 20 invites");
                }
                // Check for 50 invites bonus
                if (inviter.getInvitedUsersCount() == 50) {
                    addPoints(inviterId, 700, "invite_bonus", "Bonus for 50 invites");
                }

                mutableData.setValue(inviter);
                return Transaction.success(mutableData);
            }

            @Override
            public void onComplete(DatabaseError databaseError, boolean committed, DataSnapshot dataSnapshot) {
                if (committed) {
                    System.out.println("Inviter " + inviterId + " count updated and bonus checked.");
                } else {
                    System.err.println("Error updating inviter count: " + databaseError.getMessage());
                }
            }
        });
    }

    /**
     * Transaction မှတ်တမ်းတင်ခြင်း
     * @param userId Transaction ပြုလုပ်ခဲ့သော User ID
     * @param type Transaction အမျိုးအစား
     * @param points ရရှိသော/ထုတ်ယူသော Points
     * @param description Transaction အကြောင်းအရာ
     * @param status Withdraw Transaction အတွက် Status (e.g., "pending")
     */
    private void recordTransaction(String userId, String type, int points, String description, String status) {
        String transactionId = mDatabase.child("transactions").push().getKey();
        if (transactionId != null) {
            TransactionRecord transaction = new TransactionRecord(userId, type, points, System.currentTimeMillis(), description, status);
            mDatabase.child("transactions").child(transactionId).setValue(transaction)
                    .addOnSuccessListener(aVoid -> System.out.println("Transaction recorded: " + transactionId))
                    .addOnFailureListener(e -> System.err.println("Error recording transaction: " + e.getMessage()));
        }
    }

    /**
     * Same Device / IP ကို စစ်ဆေးခြင်း
     * @param inviterId ဖိတ်ခေါ်သူ၏ User ID
     * @param invitedDeviceId ဖိတ်ခေါ်ခံရသူ၏ Device ID
     * @param invitedIpAddress ဖိတ်ခေါ်ခံရသူ၏ IP Address
     * @param callback စစ်ဆေးပြီးနောက် ရလဒ်ကို ပြန်လည်လက်ခံမည့် Callback
     */
    private void checkSameDeviceAndIP(String inviterId, String invitedDeviceId, String invitedIpAddress, SameDeviceIPCheckCallback callback) {
        mDatabase.child("invites").orderByChild("inviterId").equalTo(inviterId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        boolean isSame = false;
                        for (DataSnapshot inviteSnapshot : dataSnapshot.getChildren()) {
                            Invite invite = inviteSnapshot.getValue(Invite.class);
                            if (invite != null) {
                                // Check if inviter has previously invited someone from the same device or IP
                                // This logic needs to be more robust for production, potentially involving a separate fraud detection service
                                if (invite.getDeviceInfo() != null &&
                                        (invitedDeviceId.equals(invite.getDeviceInfo().get("deviceId")) ||
                                         invitedIpAddress.equals(invite.getDeviceInfo().get("ipAddress")))) {
                                    isSame = true;
                                    break;
                                }
                            }
                        }
                        callback.onResult(isSame);
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        System.err.println("Error checking same device/IP: " + databaseError.getMessage());
                        callback.onResult(false); // Assume no fraud on error
                    }
                });
    }

    /**
     * Unique Invite Code တစ်ခု Generate လုပ်ခြင်း
     * @return Unique Invite Code
     */
    private String generateUniqueInviteCode() {
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    // Callback interface for same device/IP check
    interface SameDeviceIPCheckCallback {
        void onResult(boolean isSameDeviceOrIP);
    }

    // --- Data Models (Inner Classes for simplicity) ---

    public static class User {
        public String email;
        public int currentPoints;
        public String inviteCode;
        public String invitedBy;
        public int invitedUsersCount;
        public long lastLogin;
        public int dailyLoginStreak;

        public User() {
            // Default constructor required for calls to DataSnapshot.getValue(User.class)
        }

        public User(String email, int currentPoints, String inviteCode, String invitedBy, int invitedUsersCount, long lastLogin, int dailyLoginStreak) {
            this.email = email;
            this.currentPoints = currentPoints;
            this.inviteCode = inviteCode;
            this.invitedBy = invitedBy;
            this.invitedUsersCount = invitedUsersCount;
            this.lastLogin = lastLogin;
            this.dailyLoginStreak = dailyLoginStreak;
        }

        // Getters and Setters (omitted for brevity, but needed for Firebase)
        public String getEmail() { return email; }
        public int getCurrentPoints() { return currentPoints; }
        public String getInviteCode() { return inviteCode; }
        public String getInvitedBy() { return invitedBy; }
        public int getInvitedUsersCount() { return invitedUsersCount; }
        public void setInvitedUsersCount(int invitedUsersCount) { this.invitedUsersCount = invitedUsersCount; }
        public long getLastLogin() { return lastLogin; }
        public int getDailyLoginStreak() { return dailyLoginStreak; }
    }

    public static class Invite {
        public String inviterId;
        public String invitedId;
        public String status;
        public long timestamp;
        public Map<String, String> deviceInfo;

        public Invite() {}

        public Invite(String inviterId, String invitedId, String status, long timestamp, String deviceId, String ipAddress) {
            this.inviterId = inviterId;
            this.invitedId = invitedId;
            this.status = status;
            this.timestamp = timestamp;
            this.deviceInfo = new HashMap<>();
            this.deviceInfo.put("deviceId", deviceId);
            this.deviceInfo.put("ipAddress", ipAddress);
        }

        // Getters (omitted for brevity)
        public String getInviterId() { return inviterId; }
        public String getInvitedId() { return invitedId; }
        public String getStatus() { return status; }
        public long getTimestamp() { return timestamp; }
        public Map<String, String> getDeviceInfo() { return deviceInfo; }
    }

    public static class TransactionRecord {
        public String userId;
        public String type;
        public int points;
        public long timestamp;
        public String description;
        public String status; // For withdraw transactions

        public TransactionRecord() {}

        public TransactionRecord(String userId, String type, int points, long timestamp, String description, String status) {
            this.userId = userId;
            this.type = type;
            this.points = points;
            this.timestamp = timestamp;
            this.description = description;
            this.status = status;
        }

        // Getters (omitted for brevity)
        public String getUserId() { return userId; }
        public String getType() { return type; }
        public int getPoints() { return points; }
        public long getTimestamp() { return timestamp; }
        public String getDescription() { return description; }
        public String getStatus() { return status; }
    }
}
```


    /**
     * နေ့စဉ် Login ဝင်ရောက်မှုကို စစ်ဆေးပြီး Points ပေးအပ်ခြင်း
     * @param userId Login ဝင်ရောက်သော User ID
     */
    public void checkDailyLogin(String userId) {
        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                User user = dataSnapshot.getValue(User.class);
                if (user != null) {
                    long lastLoginTime = user.getLastLogin();
                    long currentTime = System.currentTimeMillis();

                    // Check if it's a new day since last login
                    if (!isSameDay(lastLoginTime, currentTime)) {
                        addPoints(userId, 2, "daily_login", "Daily login reward");
                        mDatabase.child("users").child(userId).child("lastLogin").setValue(currentTime);
                        mDatabase.child("users").child(userId).child("dailyLoginStreak").runTransaction(new Transaction.Handler() {
                            @Override
                            public Transaction.Result doTransaction(MutableData mutableData) {
                                Integer streak = mutableData.getValue(Integer.class);
                                if (streak == null) {
                                    mutableData.setValue(1);
                                } else {
                                    mutableData.setValue(streak + 1);
                                }
                                return Transaction.success(mutableData);
                            }

                            @Override
                            public void onComplete(DatabaseError databaseError, boolean committed, DataSnapshot dataSnapshot) {
                                if (committed) {
                                    System.out.println("Daily login streak updated for user " + userId);
                                } else {
                                    System.err.println("Error updating daily login streak: " + databaseError.getMessage());
                                }
                            }
                        });
                    } else {
                        System.out.println("User " + userId + " already logged in today.");
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                System.err.println("Error checking daily login: " + databaseError.getMessage());
            }
        });
    }

    /**
     * Ads ကြည့်ပြီး Points ပေးအပ်ခြင်း
     * @param userId Ads ကြည့်သော User ID
     * @param pointsEarned ရရှိသော Points အရေအတွက်
     */
    public void watchAds(String userId, int pointsEarned) {
        // In a real app, you would verify that the ad was actually watched and points are within the allowed range
        addPoints(userId, pointsEarned, "watch_ads", "Watched an ad");
    }

    /**
     * Task ပြီးမြောက်ပြီး Points ပေးအပ်ခြင်း
     * @param userId Task ပြီးမြောက်သော User ID
     * @param pointsEarned ရရှိသော Points အရေအတွက်
     * @param taskName ပြီးမြောက်သော Task ၏ အမည်
     */
    public void completeTask(String userId, int pointsEarned, String taskName) {
        // In a real app, you would verify that the task was actually completed
        addPoints(userId, pointsEarned, "task_completion", "Completed task: " + taskName);
    }

    /**
     * Points ထုတ်ယူမှု ပြုလုပ်ခြင်း
     * @param userId Points ထုတ်ယူမည့် User ID
     * @param pointsToWithdraw ထုတ်ယူမည့် Points အရေအတွက်
     * @param paymentMethod ထုတ်ယူမည့် ငွေပေးချေမှု နည်းလမ်း (e.g., "Bank Transfer", "Mobile Wallet")
     */
    public void requestWithdrawal(String userId, int pointsToWithdraw, String paymentMethod) {
        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                User user = dataSnapshot.getValue(User.class);
                if (user != null) {
                    // Get minimum withdraw points from app_config or hardcode it
                    int minimumWithdrawPoints = 1000; // Example, ideally from app_config

                    if (user.getCurrentPoints() >= pointsToWithdraw && pointsToWithdraw >= minimumWithdrawPoints) {
                        // Deduct points from user's balance
                        mDatabase.child("users").child(userId).child("currentPoints").runTransaction(new Transaction.Handler() {
                            @Override
                            public Transaction.Result doTransaction(MutableData mutableData) {
                                Integer currentPoints = mutableData.getValue(Integer.class);
                                if (currentPoints == null || currentPoints < pointsToWithdraw) {
                                    return Transaction.abort(); // Not enough points
                                }
                                mutableData.setValue(currentPoints - pointsToWithdraw);
                                return Transaction.success(mutableData);
                            }

                            @Override
                            public void onComplete(DatabaseError databaseError, boolean committed, DataSnapshot dataSnapshot) {
                                if (committed) {
                                    // Record withdrawal transaction as pending
                                    recordTransaction(userId, "withdraw", -pointsToWithdraw, "Withdrawal request via " + paymentMethod, "pending");
                                    System.out.println("Withdrawal request for user " + userId + " of " + pointsToWithdraw + " points submitted.");
                                } else {
                                    System.err.println("Error processing withdrawal for user " + userId + ": " + databaseError.getMessage());
                                }
                            }
                        });
                    } else {
                        System.out.println("Withdrawal failed for user " + userId + ": Insufficient points or below minimum withdrawal amount.");
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                System.err.println("Error checking user points for withdrawal: " + databaseError.getMessage());
            }
        });
    }

    /**
     * နေ့စွဲတူညီမှု စစ်ဆေးခြင်း
     * @param time1 ပထမအချိန် (milliseconds)
     * @param time2 ဒုတိယအချိန် (milliseconds)
     * @return နေ့စွဲတူညီပါက true, မတူညီပါက false
     */
    private boolean isSameDay(long time1, long time2) {
        java.util.Calendar cal1 = java.util.Calendar.getInstance();
        cal1.setTimeInMillis(time1);
        java.util.Calendar cal2 = java.util.Calendar.getInstance();
        cal2.setTimeInMillis(time2);

        return cal1.get(java.util.Calendar.YEAR) == cal2.get(java.util.Calendar.YEAR) &&
               cal1.get(java.util.Calendar.DAY_OF_YEAR) == cal2.get(java.util.Calendar.DAY_OF_YEAR);
    }

    // TODO: Add Getters and Setters to User, Invite, TransactionRecord classes for Firebase to work correctly
    // Example for User class:
    /*
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public int getCurrentPoints() { return currentPoints; }
    public void setCurrentPoints(int currentPoints) { this.currentPoints = currentPoints; }
    // ... and so on for all fields
    */

}
```
