# Firebase Realtime Database Structure for Reward System

ဤ Reward System အတွက် Firebase Realtime Database ၏ အခြေခံ Structure ကို အောက်ပါအတိုင်း ရေးဆွဲထားပါသည်။ ၎င်းသည် User များ၏ Points များ၊ ဖိတ်ခေါ်မှုများ (Invites) နှင့် ဝင်ငွေ/ထုတ်ယူမှု မှတ်တမ်းများကို ထိန်းသိမ်းရန် ရည်ရွယ်ပါသည်။

## 1. `users` Node

`users` node သည် အသုံးပြုသူတစ်ဦးချင်းစီ၏ အချက်အလက်များကို သိမ်းဆည်းထားမည်ဖြစ်သည်။ `userId` ကို Firebase Authentication မှ ရရှိသော UID အဖြစ် အသုံးပြုပါမည်။

```json
{
  "users": {
    "USER_ID_1": {
      "email": "user1@example.com",
      "currentPoints": 150, // လက်ရှိ Points
      "inviteCode": "ABCDEF", // ၎င်း User ၏ ဖိတ်ခေါ်ကုဒ်
      "invitedBy": "INVITER_USER_ID", // ၎င်း User ကို ဖိတ်ခေါ်ခဲ့သူ၏ ID (ရှိပါက)
      "invitedUsersCount": 5, // ၎င်း User ဖိတ်ခေါ်ထားသော User အရေအတွက်
      "lastLogin": "2026-05-03T10:00:00Z", // နောက်ဆုံး Login ဝင်ခဲ့သည့်အချိန်
      "dailyLoginStreak": 3 // နေ့စဉ် Login Streak
    },
    "USER_ID_2": {
      "email": "user2@example.com",
      "currentPoints": 200,
      "inviteCode": "GHIJKL",
      "invitedBy": null,
      "invitedUsersCount": 0,
      "lastLogin": "2026-05-02T09:30:00Z",
      "dailyLoginStreak": 0
    }
  }
}
```

### `users` Node Fields:

| Field Name          | Data Type | Description                                                              |
| :------------------ | :-------- | :----------------------------------------------------------------------- |
| `email`             | String    | အသုံးပြုသူ၏ Email (Firebase Auth မှ ရရှိ)                               |
| `currentPoints`     | Integer   | အသုံးပြုသူ၏ လက်ရှိ Points အရေအတွက်                                     |
| `inviteCode`        | String    | အသုံးပြုသူ၏ ကိုယ်ပိုင် ဖိတ်ခေါ်ကုဒ်                                       |
| `invitedBy`         | String    | ၎င်းအသုံးပြုသူကို ဖိတ်ခေါ်ခဲ့သော အသုံးပြုသူ၏ `userId` (မရှိပါက `null`)    |
| `invitedUsersCount` | Integer   | ၎င်းအသုံးပြုသူ ဖိတ်ခေါ်ထားသော အသုံးပြုသူ အရေအတွက်                      |
| `lastLogin`         | String    | နောက်ဆုံး Login ဝင်ခဲ့သည့်အချိန် (ISO 8601 format)                       |
| `dailyLoginStreak`  | Integer   | နေ့စဉ် Login ဝင်ရောက်မှု ဆက်တိုက်အရေအတွက်                               |

## 2. `invites` Node

`invites` node သည် ဖိတ်ခေါ်မှုတစ်ခုချင်းစီ၏ အခြေအနေကို မှတ်တမ်းတင်ထားမည်ဖြစ်သည်။ ၎င်းသည် ဖိတ်ခေါ်သူ (inviter) နှင့် ဖိတ်ခေါ်ခံရသူ (invited) အကြား ဆက်စပ်မှုကို ခြေရာခံရန် အရေးကြီးပါသည်။ `inviteId` ကို ဖိတ်ခေါ်သူ၏ `userId` နှင့် ဖိတ်ခေါ်ခံရသူ၏ `userId` ပေါင်းစပ်ပြီး Hash လုပ်ထားသော String အဖြစ် အသုံးပြုနိုင်ပါသည်။ သို့မဟုတ် Firebase Push ID ကိုလည်း အသုံးပြုနိုင်ပါသည်။

```json
{
  "invites": {
    "INVITE_ID_1": {
      "inviterId": "USER_ID_1",
      "invitedId": "USER_ID_3",
      "status": "registered", // installed, registered, active
      "timestamp": "2026-05-03T10:15:00Z",
      "deviceInfo": {
        "ipAddress": "192.168.1.1",
        "deviceId": "DEVICE_ID_XYZ"
      }
    },
    "INVITE_ID_2": {
      "inviterId": "USER_ID_1",
      "invitedId": "USER_ID_4",
      "status": "installed",
      "timestamp": "2026-05-03T11:00:00Z",
      "deviceInfo": {
        "ipAddress": "192.168.1.2",
        "deviceId": "DEVICE_ID_ABC"
      }
    }
  }
}
```

### `invites` Node Fields:

| Field Name     | Data Type | Description                                                              |
| :------------- | :-------- | :----------------------------------------------------------------------- |
| `inviterId`    | String    | ဖိတ်ခေါ်သူ၏ `userId`                                                     |
| `invitedId`    | String    | ဖိတ်ခေါ်ခံရသူ၏ `userId`                                                  |
| `status`       | String    | ဖိတ်ခေါ်မှု၏ အခြေအနေ (`installed`, `registered`, `active`)              |
| `timestamp`    | String    | ဖိတ်ခေါ်မှု မှတ်တမ်းတင်ခဲ့သည့်အချိန် (ISO 8601 format)                    |
| `deviceInfo`   | Object    | ဖိတ်ခေါ်ခံရသူ၏ Device အချက်အလက်များ (Same device/IP စစ်ဆေးရန်)         |
| `ipAddress`    | String    | ဖိတ်ခေါ်ခံရသူ၏ IP Address                                                |
| `deviceId`     | String    | ဖိတ်ခေါ်ခံရသူ၏ Device ID                                                 |

## 3. `transactions` Node

`transactions` node သည် Points ရရှိမှု သို့မဟုတ် ထုတ်ယူမှု မှတ်တမ်းများကို သိမ်းဆည်းထားမည်ဖြစ်သည်။

```json
{
  "transactions": {
    "TRANSACTION_ID_1": {
      "userId": "USER_ID_1",
      "type": "invite_bonus", // daily_login, watch_ads, task_completion, withdraw
      "points": 50, // ရရှိသော/ထုတ်ယူသော Points
      "timestamp": "2026-05-03T12:00:00Z",
      "description": "Bonus for 10 invites"
    },
    "TRANSACTION_ID_2": {
      "userId": "USER_ID_2",
      "type": "daily_login",
      "points": 2,
      "timestamp": "2026-05-03T08:00:00Z",
      "description": "Daily login reward"
    },
    "TRANSACTION_ID_3": {
      "userId": "USER_ID_1",
      "type": "withdraw",
      "points": -1000,
      "timestamp": "2026-05-03T15:00:00Z",
      "description": "Withdrawal of 100 Baht",
      "status": "pending" // pending, completed, failed
    }
  }
}
```

### `transactions` Node Fields:

| Field Name    | Data Type | Description                                                              |
| :------------ | :-------- | :----------------------------------------------------------------------- |
| `userId`      | String    | Transaction ပြုလုပ်ခဲ့သော အသုံးပြုသူ၏ `userId`                          |
| `type`        | String    | Transaction အမျိုးအစား (`daily_login`, `watch_ads`, `task_completion`, `invite_bonus`, `withdraw`) |
| `points`      | Integer   | ရရှိသော သို့မဟုတ် ထုတ်ယူသော Points အရေအတွက် (ထုတ်ယူပါက အနုတ်လက္ခဏာ) |
| `timestamp`   | String    | Transaction ပြုလုပ်ခဲ့သည့်အချိန် (ISO 8601 format)                       |
| `description` | String    | Transaction အကြောင်းအရာ အကျဉ်းချုပ်                                     |
| `status`      | String    | ထုတ်ယူမှုအတွက် အခြေအနေ (`pending`, `completed`, `failed`) (Withdraw type အတွက်သာ) |

## 4. `app_config` Node (Optional)

Global configuration များကို သိမ်းဆည်းရန်အတွက် `app_config` node ကို အသုံးပြုနိုင်သည်။ ဥပမာအားဖြင့် Point Conversion Rate, Minimum Withdraw Points စသည်တို့ကို သိမ်းဆည်းနိုင်သည်။

```json
{
  "app_config": {
    "pointConversionRate": {
      "points": 100,
      "currency": "THB",
      "amount": 10
    },
    "minimumWithdrawPoints": 1000,
    "inviteRewardPoints": 5,
    "inviteBonusPoints": 50,
    "dailyLoginPoints": 2,
    "watchAdsPointsRange": {
      "min": 3,
      "max": 5
    },
    "taskPointsRange": {
      "min": 5,
      "max": 10
    }
  }
}
```

### `app_config` Node Fields:

| Field Name              | Data Type | Description                                                              |
| :---------------------- | :-------- | :----------------------------------------------------------------------- |
| `pointConversionRate`   | Object    | Points ကို ငွေကြေးအဖြစ် ပြောင်းလဲသည့်နှုန်း                             |
| `minimumWithdrawPoints` | Integer   | အနည်းဆုံး ထုတ်ယူနိုင်သည့် Points အရေအတွက်                             |
| `inviteRewardPoints`    | Integer   | ဖိတ်ခေါ်မှုတစ်ခုအတွက် ရရှိမည့် Points                                    |
| `inviteBonusPoints`     | Integer   | 10 ယောက်ပြည့်ပါက ရရှိမည့် Bonus Points                                  |
| `dailyLoginPoints`      | Integer   | နေ့စဉ် Login အတွက် ရရှိမည့် Points                                      |
| `watchAdsPointsRange`   | Object    | Ads ကြည့်ခြင်းအတွက် ရရှိမည့် Points အနည်းဆုံး/အများဆုံး                 |
| `taskPointsRange`       | Object    | Task လုပ်ခြင်းအတွက် ရရှိမည့် Points အနည်းဆုံး/အများဆုံး                 |

ဤ Structure သည် Reward System ၏ လိုအပ်ချက်များကို ဖြည့်ဆည်းပေးနိုင်ပြီး လိုအပ်သလို ထပ်မံတိုးချဲ့နိုင်ပါသည်။
