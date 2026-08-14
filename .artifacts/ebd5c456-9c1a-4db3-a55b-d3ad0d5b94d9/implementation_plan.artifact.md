# Implementation Plan - Bug Fixes and Reliability Improvements

This plan addresses the critical bugs identified in the background scheduling, security, and notification logic.

## Proposed Changes

### [Component] Android Manifest

#### [MODIFY] [AndroidManifest.xml](file:///E:/DESCO/DescoSmartApp/app/src/main/AndroidManifest.xml)
- Change `BootReceiver` from `android:exported="false"` to `android:exported="true"`.
- **Reason:** Required for receiving system broadcasts like `BOOT_COMPLETED` on Android 12+.

---

### [Component] WorkManager & Background Logic

#### [MODIFY] [WorkScheduler.java](file:///E:/DESCO/DescoSmartApp/app/src/main/java/com/example/descosmartapp/worker/WorkScheduler.java)
- Change `ExistingWorkPolicy.APPEND_OR_REPLACE` to `ExistingWorkPolicy.REPLACE` in the `enqueue` method.
- **Reason:** Prevents the accumulation of long chains of finished work in the WorkManager internal database, improving performance and reliability.

#### [MODIFY] [BalanceCheckWorker.java](file:///E:/DESCO/DescoSmartApp/app/src/main/java/com/example/descosmartapp/worker/BalanceCheckWorker.java)
- Update `doWork()` logic to ensure `WorkScheduler.scheduleNextFromWorker()` is called even if the current task fails (e.g., due to network error).
- **Reason:** Ensures the background checking cycle continues to the next scheduled time slot even if one run fails.
- Update `checkMeter()` to record the "low balance" state even if notification permission is denied, to avoid repeated redundant checks.

---

### [Component] Networking & Security

#### [MODIFY] [ApiClient.java](file:///E:/DESCO/DescoSmartApp/app/src/main/java/com/example/descosmartapp/api/ApiClient.java)
- Update the custom `X509TrustManager` to re-throw `CertificateException` if the certificate chain is invalid, while still allowing the specific DESCO hostname compatibility logic if necessary.
- **Reason:** Improves security by preventing blind trust in all certificates, reducing vulnerability to Man-in-the-Middle (MitM) attacks.

## Verification Plan

### Automated Tests
- I will run `gradle_build` to ensure the changes compile correctly.

### Manual Verification
- Verify that `WorkManager` tasks are correctly enqueued using `adb shell dumpsys jobscheduler` (if applicable) or by checking logs.
- Trigger a mock low balance and verify that the alert state is saved in `SharedPreferences`.
