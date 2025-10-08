package com.ads.qtonz.admob;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleObserver;
import androidx.lifecycle.OnLifecycleEvent;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.ads.qtonz.R;
import com.ads.qtonz.billing.AppPurchase;
import com.ads.qtonz.config.QtonzAdConfig;
import com.ads.qtonz.dialog.PrepareLoadingAdsDialog;
import com.ads.qtonz.dialog.ResumeLoadingDialog;
import com.ads.qtonz.event.QtonzAppFlyerLogEventManager;
import com.ads.qtonz.event.QtonzLogEventManager;
import com.ads.qtonz.funtion.AdCallback;
import com.ads.qtonz.funtion.AdType;
import com.appsflyer.AppsFlyerLib;
import com.google.ads.mediation.admob.AdMobAdapter;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdValue;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppOpenManager implements Application.ActivityLifecycleCallbacks, LifecycleObserver {
    private static final String TAG = "AppOpenManager";

    private static volatile AppOpenManager INSTANCE;
    private AppOpenAd appResumeAd = null;
    private AppOpenAd splashAd = null;
    private AppOpenAd.AppOpenAdLoadCallback loadCallback;

    private AppOpenAd.AppOpenAdLoadCallback loadCallbackHigh;
    private AppOpenAd.AppOpenAdLoadCallback loadCallbackMedium;
    private AppOpenAd.AppOpenAdLoadCallback loadCallbackAll;

    private AppOpenAd.AppOpenAdLoadCallback loadCallbackOpen;
    public FullScreenContentCallback fullScreenContentCallback;

    public boolean isAppResumeClose = false;

    private String appResumeAdId;
    private String splashAdId;

    private Activity currentActivity;

    private Application myApplication;

    private static boolean isShowingAd = false;
    private long appResumeLoadTime = 0;
    private long splashLoadTime = 0;
    private int splashTimeout = 0;

    private boolean isInitialized = false;
    private boolean isAppResumeEnabled = true;
    private boolean isInterstitialShowing = false;
    private boolean enableScreenContentCallback = false;
    private boolean disableAdResumeByClickAction = false;
    private final List<Class> disabledAppOpenList;
    private Class splashActivity;
    private boolean isTimeout = false;
    private AppOpenAd splashAdHigh = null;
    private AppOpenAd splashAdMedium = null;
    private AppOpenAd splashAdAll = null;

    private AppOpenAd splashAdOpen = null;
    private InterstitialAd splashAdInter = null;

    private int statusHigh = -1;
    private int statusMedium = -1;
    private int statusAll = -1;

    private int statusOpen = -1;
    private int statusInter = -1;

    private final int Type_Loading = 0;
    private final int Type_Load_Success = 1;
    private final int Type_Load_Fail = 2;
    private final int Type_Show_Success = 3;
    private final int Type_Show_Fail = 4;

    private boolean isAppOpenShowed = false;
    private Dialog dialog = null;
    private Dialog dialogSplash = null;
    private CountDownTimer timerListenInter = null;
    private long currentTime = 0;
    private long timeRemaining = 0;

    private Handler timeoutHandler;

    public AppOpenAd getSplashAd() {
        return splashAd;
    }

    public void setSplashAd(AppOpenAd splashAd) {
        this.splashAd = splashAd;
    }

    private AppOpenManager() {
        disabledAppOpenList = new ArrayList<>();
    }

    public static synchronized AppOpenManager getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new AppOpenManager();
        }
        return INSTANCE;
    }

    public void init(Application application, String appOpenAdId) {
        isInitialized = true;
        disableAdResumeByClickAction = false;
        this.myApplication = application;
        this.myApplication.registerActivityLifecycleCallbacks(this);
        ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
        this.appResumeAdId = appOpenAdId;
    }

    public boolean isInitialized() {
        return isInitialized;
    }

    public void setInitialized(boolean initialized) {
        isInitialized = initialized;
    }

    public void setEnableScreenContentCallback(boolean enableScreenContentCallback) {
        this.enableScreenContentCallback = enableScreenContentCallback;
    }

    public boolean isInterstitialShowing() {
        return isInterstitialShowing;
    }

    public void setInterstitialShowing(boolean interstitialShowing) {
        isInterstitialShowing = interstitialShowing;
    }

    public void disableAdResumeByClickAction() {
        disableAdResumeByClickAction = true;
    }

    public void setDisableAdResumeByClickAction(boolean disableAdResumeByClickAction) {
        this.disableAdResumeByClickAction = disableAdResumeByClickAction;
    }

    public boolean isShowingAd() {
        return isShowingAd;
    }

    public void disableAppResumeWithActivity(Class activityClass) {
        Log.d(TAG, "disableAppResumeWithActivity: " + activityClass.getName());
        disabledAppOpenList.add(activityClass);
    }

    public void enableAppResumeWithActivity(Class activityClass) {
        Log.d(TAG, "enableAppResumeWithActivity: " + activityClass.getName());
        disabledAppOpenList.remove(activityClass);
    }

    public void disableAppResume() {
        isAppResumeEnabled = false;
    }

    public void enableAppResume() {
        isAppResumeEnabled = true;
    }

    public void setSplashActivity(Class splashActivity) {
        this.splashActivity = splashActivity;
    }

    public void setSplashActivity(Class splashActivity, String adId, int timeoutInMillis) {
        this.splashActivity = splashActivity;
        splashAdId = adId;
        this.splashTimeout = timeoutInMillis;
    }

    public void setAppResumeAdId(String appResumeAdId) {
        this.appResumeAdId = appResumeAdId;
    }

    public void setFullScreenContentCallback(FullScreenContentCallback callback) {
        this.fullScreenContentCallback = callback;
    }

    public void removeFullScreenContentCallback() {
        this.fullScreenContentCallback = null;
    }

    // Send ad revenue to AppsFlyer


    public void fetchAd(final boolean isSplash) {
        Log.d(TAG, "fetchAd: isSplash = " + isSplash);
        if (AppPurchase.getInstance().isPurchased(myApplication.getApplicationContext())) {
            return;
        }

        if (isAdAvailable(isSplash)) {
            return;
        }

        loadCallback = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(AppOpenAd ad) {
                Log.d(TAG, "onAppOpenAdLoaded: isSplash = " + isSplash);

                if (!isSplash)
                {

                    ad.setOnPaidEventListener(adValue -> {
                        QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, ad.getAdUnitId(), ad.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                    });


                    AppOpenManager.this.appResumeAd = ad;
                    AppOpenManager.this.appResumeLoadTime = (new Date()).getTime();
                }
                else
                {
                    ad.setOnPaidEventListener(adValue -> {
                        QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, ad.getAdUnitId(), ad.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                    });

                    AppOpenManager.this.splashAd = ad;
                    AppOpenManager.this.setSplashAd(ad);
                    AppOpenManager.this.splashLoadTime = (new Date()).getTime();
                }

                ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        Log.e(TAG,"fetchAd onAdImpression");
                        Log.e(TAG,"fetchAd onAdImpression ID : " + ad.getAdUnitId());

                    }
                });

            }
            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.d(TAG, "onAppOpenAdFailedToLoad: isSplash" + isSplash + " message " + loadAdError.getMessage());
            }
        };

        if (currentActivity != null) {
            if (AppPurchase.getInstance().isPurchased(currentActivity))
                return;
            if (Arrays.asList(currentActivity.getResources().getStringArray(R.array.list_id_test)).contains(isSplash ? splashAdId : appResumeAdId)) {
                showTestIdAlert(currentActivity, isSplash, isSplash ? splashAdId : appResumeAdId);
            }
        }
        AdRequest request = getAdRequest();
        AppOpenAd.load(myApplication, isSplash ? splashAdId : appResumeAdId, request, loadCallback);
    }

    @SuppressLint("MissingPermission")
    private void showTestIdAlert(Context context, boolean isSplash, String id) {
        Notification notification = new NotificationCompat.Builder(context, "warning_ads")
                .setContentTitle("Found test ad id")
                .setContentText((isSplash ? "Splash Ads: " : "AppResume Ads: " + id))
                .setSmallIcon(R.drawable.ic_warning)
                .build();

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        notification.flags |= Notification.FLAG_AUTO_CANCEL;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("warning_ads",
                    "Warning Ads",
                    NotificationManager.IMPORTANCE_LOW);
            notificationManager.createNotificationChannel(channel);
        }
        notificationManager.notify(isSplash ? Admob.SPLASH_ADS : Admob.RESUME_ADS, notification);
    }

    public String isTCFCheck() {
        return myApplication.getSharedPreferences(myApplication.getPackageName() + "_preferences", 0).getString("IABTCF_PurposeConsents", "");
    }

    public String isTCFCheckString() {
        return myApplication.getSharedPreferences(myApplication.getPackageName() + "_preferences", 0).getString("IABTCF_TCString", "");
    }

    private AdRequest getAdRequest() {
        Bundle bundle = new Bundle();
        if (isTCFCheck().equals("0")) {
            bundle.putString("npa", "1");
        }
        bundle.putString("IABTCF_TCString", isTCFCheckString());
        return new AdRequest.Builder().addNetworkExtrasBundle(AdMobAdapter.class, bundle).build();
    }

    private boolean wasLoadTimeLessThanNHoursAgo(long loadTime, long numHours) {
        long dateDifference = (new Date()).getTime() - loadTime;
        long numMilliSecondsPerHour = 3600000;
        return (dateDifference < (numMilliSecondsPerHour * numHours));
    }

    public boolean isAdAvailable(boolean isSplash) {
        long loadTime = isSplash ? splashLoadTime : appResumeLoadTime;
        boolean wasLoadTimeLessThanNHoursAgo = wasLoadTimeLessThanNHoursAgo(loadTime, 4);
        Log.d(TAG, "isAdAvailable: " + wasLoadTimeLessThanNHoursAgo);
        return (isSplash ? splashAd != null : appResumeAd != null) && wasLoadTimeLessThanNHoursAgo;
    }

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(Activity activity) {
        currentActivity = activity;
        Log.d(TAG, "onActivityStarted: " + currentActivity);
    }

    @Override
    public void onActivityResumed(Activity activity) {
        currentActivity = activity;
        Log.d(TAG, "onActivityResumed: " + currentActivity);
    }

    @Override
    public void onActivityStopped(Activity activity) {
    }

    @Override
    public void onActivityPaused(Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle bundle) {
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        currentActivity = null;
        Log.d(TAG, "onActivityDestroyed: null");
    }

    public void showAdIfAvailable(final boolean isSplash) {
        if (currentActivity == null || AppPurchase.getInstance().isPurchased(currentActivity)) {
            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                fullScreenContentCallback.onAdDismissedFullScreenContent();
            }
            return;
        }

        Log.d(TAG, "showAdIfAvailable: " + ProcessLifecycleOwner.get().getLifecycle().getCurrentState());
        Log.d(TAG, "showAd isSplash: " + isSplash);
        if (!ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            Log.d(TAG, "showAdIfAvailable: return");
            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                fullScreenContentCallback.onAdDismissedFullScreenContent();
            }
            return;
        }

        if (!isShowingAd && isAdAvailable(isSplash)) {
            Log.d(TAG, "Will show ad isSplash:" + isSplash);
            for (Class activity : disabledAppOpenList) {
                if (activity.getName().equals(currentActivity.getClass().getName())) {
                    Log.d(TAG, "onStart: activity is disabled");
                    return;
                }
            }
            if (isSplash) {
                showAdsWithLoading();
            } else {
                showResumeAds();
            }
        } else {
            Log.d(TAG, "Ad is not ready" + isSplash);
            if (!isSplash) {
                fetchAd(false);
            }
            if (isSplash && isShowingAd && isAdAvailable(true)) {
                showAdsWithLoading();
            }
        }
    }

    private void showAdsWithLoading() {
        if (ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            dialogSplash = null;
            try {
                dialogSplash = new PrepareLoadingAdsDialog(currentActivity);
                try {
                    dialogSplash.show();
                } catch (Exception e) {
                    if (fullScreenContentCallback != null && enableScreenContentCallback) {
                        fullScreenContentCallback.onAdDismissedFullScreenContent();
                    }
                    return;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            final Dialog finalDialog = dialogSplash;
            new Handler().postDelayed(() -> {
                if (splashAd != null) {
                    splashAd.setFullScreenContentCallback(
                            new FullScreenContentCallback() {
                                @Override
                                public void onAdDismissedFullScreenContent() {
                                    appResumeAd = null;
                                    isAppResumeClose = true;
                                    Admob.getInstance().savedTime = System.currentTimeMillis();
                                    Admob.getInstance().currentClicked = 0;

                                    if (fullScreenContentCallback != null && enableScreenContentCallback) {
                                        fullScreenContentCallback.onAdDismissedFullScreenContent();
                                        enableScreenContentCallback = false;
                                    }
                                    isShowingAd = false;
                                    fetchAd(true);
                                }

                                @Override
                                public void onAdFailedToShowFullScreenContent(AdError adError) {
                                    if (fullScreenContentCallback != null && enableScreenContentCallback) {
                                        fullScreenContentCallback.onAdFailedToShowFullScreenContent(adError);
                                    }
                                }

                                @Override
                                public void onAdShowedFullScreenContent() {
                                    if (fullScreenContentCallback != null && enableScreenContentCallback) {
                                        fullScreenContentCallback.onAdShowedFullScreenContent();
                                    }
                                    isShowingAd = true;
                                    splashAd = null;
                                }

                                @Override
                                public void onAdClicked() {
                                    super.onAdClicked();
                                    if (currentActivity != null) {
                                        QtonzLogEventManager.logClickAdsEvent(currentActivity, splashAdId);
                                        if (fullScreenContentCallback != null) {
                                            fullScreenContentCallback.onAdClicked();
                                        }
                                    }
                                }
                            });
                    splashAd.show(currentActivity);
                }
            }, 800);
        }
    }

    public boolean isSplashScreen = false;

    private void showResumeAds() {
        Log.e("showResumeAds", "=>" + isSplashScreen);
        if (appResumeAd == null || currentActivity == null || AppPurchase.getInstance().isPurchased(currentActivity)) {
            return;
        }

        if (ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            try {
                dismissDialogLoading();
                dialog = new ResumeLoadingDialog(currentActivity);
                try {
                    dialog.show();
                } catch (Exception e) {
                    if (fullScreenContentCallback != null && enableScreenContentCallback) {
                        fullScreenContentCallback.onAdDismissedFullScreenContent();
                    }
                    return;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            if (appResumeAd != null) {
                appResumeAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdDismissedFullScreenContent() {
                        appResumeAd = null;
                        isAppResumeClose = true;
                        Log.e("qqqqq", "onAdDismissedFullScreenContent  => "+enableScreenContentCallback );
                        Log.e("qqqqq", "onAdDismissedFullScreenContent f => "+fullScreenContentCallback );

                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;

                        if (fullScreenContentCallback != null && enableScreenContentCallback) {
                            fullScreenContentCallback.onAdDismissedFullScreenContent();
                        }
                        isShowingAd = false;
                        fetchAd(false);

                        dismissDialogLoading();
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(AdError adError) {
                        Log.e(TAG, "onAdFailedToShowFullScreenContent: " + adError.getMessage());
                        if (fullScreenContentCallback != null && enableScreenContentCallback) {
                            fullScreenContentCallback.onAdFailedToShowFullScreenContent(adError);
                        }

                        if (currentActivity != null && !currentActivity.isDestroyed() && dialog != null && dialog.isShowing()) {
                            Log.d(TAG, "dismiss dialog loading ad open: ");
                            try {
                                dialog.dismiss();
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                        appResumeAd = null;
                        isShowingAd = false;
                        fetchAd(false);
                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        if (fullScreenContentCallback != null && enableScreenContentCallback) {
                            fullScreenContentCallback.onAdShowedFullScreenContent();
                        }
                        isShowingAd = true;
                        appResumeAd = null;
                    }

                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        if (currentActivity != null) {
                            QtonzLogEventManager.logClickAdsEvent(currentActivity, appResumeAdId);
                            if (fullScreenContentCallback != null) {
                                fullScreenContentCallback.onAdClicked();
                            }
                        }
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        if (currentActivity != null) {
                            if (fullScreenContentCallback != null) {
                                fullScreenContentCallback.onAdImpression();
                            }
                        }
                    }
                });
                appResumeAd.show(currentActivity);
            } else {
                dismissDialogLoading();
            }
        }
    }

    public void loadSplashOpenHighFloor(Class splashActivity, Activity activity, String idOpenHigh, String idOpenMedium, String idOpenAll, int timeOutOpen, AdCallback adListener) {
        isAppOpenShowed = false;

        statusHigh = Type_Loading;
        statusMedium = Type_Loading;
        statusAll = Type_Loading;

        if (AppPurchase.getInstance().isPurchased(activity)) {
            if (adListener != null) {
                adListener.onNextAction();
            }
            return;
        }

        new Handler().postDelayed(() -> {
            if (adListener != null && !isAppOpenShowed) {
                isAppOpenShowed = true;
                adListener.onNextAction();
            }
        }, timeOutOpen);

        AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenHigh, timeOutOpen);

        loadCallbackHigh = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                Log.d(TAG, "loadCallbackHigh: onAdLoaded");

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                if (adListener != null) {
                    adListener.onAdLoadedHigh();
                }

                appOpenAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        disableAdResumeByClickAction = true;
                        if (adListener != null) {
                            adListener.onAdClickedHigh();
                        }
                    }

                    @Override
                    public void onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent();
                        isAppResumeClose = true;
                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;
                        if (adListener != null) {
                            adListener.onNextAction();
                        }
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        super.onAdFailedToShowFullScreenContent(adError);
                        Log.e(TAG, "onAdFailedToShowFullScreenContent: High");

                        statusHigh = Type_Load_Fail;

                        if (splashAdHigh != null && statusMedium == Type_Load_Success && !isAppOpenShowed) {
                            AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenMedium, timeOutOpen);
                            if (splashAdMedium != null) {
                                splashAdMedium.show(activity);
                            }
                        }
                        splashAdHigh = null;

                        if (adListener != null) {
                            adListener.onAdFailedToShowHigh(adError);
                        }
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        Log.e(TAG, "loadSplashOpenHighFloor: onAdImpression");
                        Log.e(TAG, "loadSplashOpenHighFloor: onAdImpression ID"+appOpenAd.getAdUnitId());

                        isAppOpenShowed = true;

                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent();
                    }
                });

                splashAdHigh = appOpenAd;
                splashLoadTime = new Date().getTime();


                if (!isAppOpenShowed) {
                    splashAdHigh.show(currentActivity);
                }
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.d(TAG, "loadCallbackHigh: onAdFailedToLoad");
                statusHigh = Type_Load_Fail;
                if (splashAdHigh == null) {
                    if (statusMedium == Type_Load_Success && !isAppOpenShowed) {
                        AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenMedium, timeOutOpen);
                        if (splashAdMedium != null) {
                            splashAdMedium.show(activity);
                        }
                    }
                }
                if (splashAdMedium == null && splashAdAll == null && statusMedium == Type_Load_Fail && statusAll == Type_Load_Fail) {
                    if (adListener != null && !isAppOpenShowed) {
                        isAppOpenShowed = true;
                        adListener.onNextAction();
                    }
                }
            }
        };

        loadCallbackMedium = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                Log.d(TAG, "loadCallbackMedium: onAdLoaded");
                if (adListener != null) {
                    adListener.onAdLoaded();
                }

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                statusMedium = Type_Load_Success;
                splashAdMedium = appOpenAd;
                if ((statusHigh == Type_Load_Fail || statusHigh == Type_Load_Success) && (statusAll == Type_Load_Fail || statusAll == Type_Load_Success || statusAll == Type_Loading) && !isAppOpenShowed) {
                    AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenMedium, timeOutOpen);
                    if (splashAdMedium != null) {
                        splashAdMedium.show(activity);
                    }
                }

                splashAdMedium.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        disableAdResumeByClickAction = true;
                        if (adListener != null) {
                            adListener.onAdClickedMedium();
                        }


                    }

                    @Override
                    public void onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent();
                        isAppResumeClose = true;
                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;
                        if (adListener != null) {
                            adListener.onNextAction();
                        }
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        super.onAdFailedToShowFullScreenContent(adError);
                        Log.e(TAG, "onAdFailedToShowFullScreenContent: Medium");

                        splashAdMedium = null;
                        statusMedium = Type_Load_Fail;

                        if (statusAll == Type_Load_Success && !isAppOpenShowed) {
                            AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenAll, timeOutOpen);
                            if (splashAdAll != null && !isAppOpenShowed) {
                                splashAdAll.show(activity);
                            }
                        }

                        if (adListener != null) {
                            adListener.onAdFailedToShowMedium(adError);
                        }
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        Log.e(TAG, "loadSplashOpenHighFloor onAdImpression: Medium");
                        Log.e(TAG, "loadSplashOpenHighFloor onAdImpression: Medium ID "+appOpenAd.getAdUnitId());
                        isAppOpenShowed = true;

                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent();
                    }
                });
                splashLoadTime = new Date().getTime();

            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.d(TAG, "loadCallbackMedium: onAdFailedToLoad");
                splashAdMedium = null;
                statusMedium = Type_Load_Fail;

                if (splashAdHigh == null && splashAdAll == null && statusHigh == Type_Load_Fail && statusAll == Type_Load_Fail) {
                    if (adListener != null && !isAppOpenShowed) {
                        isAppOpenShowed = true;
                        adListener.onNextAction();
                    }
                }
            }
        };

        loadCallbackAll = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                Log.d(TAG, "loadCallbackAll: onAdLoaded");
                if (adListener != null) {
                    adListener.onAdLoadedAll();
                }

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                splashAdAll = appOpenAd;
                statusAll = Type_Load_Success;

                if ((statusHigh == Type_Load_Fail || statusHigh == Type_Load_Success) && (statusMedium == Type_Load_Fail || statusMedium == Type_Load_Success) && !isAppOpenShowed) {
                    AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenAll, timeOutOpen);
                    if (splashAdAll != null) {
                        splashAdAll.show(activity);
                    }
                }

                splashAdAll.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        disableAdResumeByClickAction = true;
                        if (adListener != null) {
                            adListener.onAdClickedAll();
                        }
                    }

                    @Override
                    public void onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent();
                        isAppResumeClose = true;
                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;
                        if (adListener != null) {
                            adListener.onNextAction();
                        }
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        super.onAdFailedToShowFullScreenContent(adError);
                        Log.e(TAG, "onAdFailedToShowFullScreenContent: All");

                        splashAdAll = null;
                        statusAll = Type_Load_Fail;

                        if (statusHigh == Type_Load_Fail && statusMedium == Type_Load_Fail) {
                            if (adListener != null && !isAppOpenShowed) {
                                adListener.onNextAction();
                            }
                        }

                        if (adListener != null) {
                            adListener.onAdFailedToShowAll(adError);
                        }
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        isAppOpenShowed = true;
                        Log.e(TAG, "loadSplashOpenHighFloor onAdImpression: All");
                        Log.e(TAG, "loadSplashOpenHighFloor onAdImpression: All ID " + appOpenAd.getAdUnitId());

                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent();
                    }
                });

                splashLoadTime = new Date().getTime();

            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.d(TAG, "loadCallbackAll: onAdFailedToLoad");
                splashAdAll = null;
                statusAll = Type_Load_Fail;

                if (splashAdHigh == null && splashAdMedium == null && statusHigh == Type_Load_Fail && statusMedium == Type_Load_Fail) {
                    if (adListener != null && !isAppOpenShowed) {
                        isAppOpenShowed = true;
                        adListener.onNextAction();
                    }
                }
            }
        };

        AdRequest request = getAdRequest();
        AppOpenAd.load(myApplication, idOpenHigh, request, loadCallbackHigh);
        AppOpenAd.load(myApplication, idOpenMedium, request, loadCallbackMedium);
        AppOpenAd.load(myApplication, idOpenAll, request, loadCallbackAll);
    }

    public void loadSplashOpenAndInter(Class splashActivity, AppCompatActivity activity, String idOpen, String idInter, int timeOutOpen, AdCallback adListener) {
        isAppOpenShowed = false;
        statusOpen = Type_Loading;
        statusInter = Type_Loading;

        if (AppPurchase.getInstance().isPurchased(activity)) {
            if (adListener != null) {
                adListener.onNextAction();
            }
            return;
        }

        new Handler().postDelayed(() -> {
            if (adListener != null && !isAppOpenShowed && splashAdOpen == null && splashAdInter == null) {
                isAppOpenShowed = true;
                adListener.onNextAction();
            }
        }, timeOutOpen);

        AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpen, timeOutOpen);

        loadCallbackOpen = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                Log.d(TAG, "loadCallbackOpen: onAdLoaded");
                if (adListener != null) {
                    adListener.onAdLoadedHigh();
                }

                Log.e(TAG, "loadSplashOpenAndInter loadAppOpenAds ==> onAdImpression");
                Log.e(TAG, "loadSplashOpenAndInter loadAppOpenAds ==> onAdImpression ID "+appOpenAd.getAdUnitId());

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });


                splashAdOpen = appOpenAd;
                splashAdOpen.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        disableAdResumeByClickAction = true;
                        if (adListener != null) {
                            adListener.onAdClickedHigh();
                        }
                    }

                    @Override
                    public void onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent();
                        isAppResumeClose = true;
                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;
                        if (adListener != null) {
                            adListener.onNextAction();
                        }
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        super.onAdFailedToShowFullScreenContent(adError);
                        Log.e(TAG, "onAdFailedToShowFullScreenContent: Open");

                        statusOpen = Type_Load_Fail;
                        splashAdOpen = null;

                        long time = timeOutOpen - (System.currentTimeMillis() - currentTime);

                        if (timerListenInter == null) {
                            timerListenInter = new CountDownTimer(time, 1000) {
                                @Override
                                public void onTick(long l) {
                                    if (statusInter == Type_Load_Success && !isAppOpenShowed) {
                                        isAppOpenShowed = true;
                                        Admob.getInstance().onShowSplash(activity, adListener, splashAdInter);
                                    } else if (statusInter == Type_Load_Fail && !isAppOpenShowed) {
                                        if (adListener != null) {
                                            isAppOpenShowed = true;
                                            adListener.onNextAction();
                                        }
                                    }
                                }

                                @Override
                                public void onFinish() {
                                    if (!isAppOpenShowed) {
                                        if (adListener != null) {
                                            isAppOpenShowed = true;
                                            adListener.onNextAction();
                                        }
                                    }
                                }
                            }.start();
                        }
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        isAppOpenShowed = true;


                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent();
                    }
                });
                splashLoadTime = new Date().getTime();
                if (!isAppOpenShowed) {
                    splashAdOpen.show(currentActivity);
                }
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.d(TAG, "loadCallbackOpen: onAdFailedToLoad");
                statusOpen = Type_Load_Fail;
                splashAdOpen = null;

                long time = timeOutOpen - (System.currentTimeMillis() - currentTime);

                if (statusInter != Type_Loading) {
                    if (adListener != null && !isAppOpenShowed) {
                        isAppOpenShowed = true;
                        adListener.onNextAction();
                    }
                } else {
                    timerListenInter = new CountDownTimer(time, 1000) {
                        @Override
                        public void onTick(long l) {
                            if (statusInter == Type_Load_Success && !isAppOpenShowed) {
                                isAppOpenShowed = true;
                                Admob.getInstance().onShowSplash(activity, adListener, splashAdInter);
                            } else if (statusInter == Type_Load_Fail && !isAppOpenShowed) {
                                if (adListener != null) {
                                    isAppOpenShowed = true;
                                    adListener.onNextAction();
                                }
                            }
                        }

                        @Override
                        public void onFinish() {
                            if (!isAppOpenShowed) {
                                if (adListener != null) {
                                    isAppOpenShowed = true;
                                    adListener.onNextAction();
                                }
                            }
                        }
                    }.start();
                }
            }
        };

        InterstitialAd.load(activity, idInter, getAdRequest(),
                new InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull InterstitialAd interstitialAd) {
                        if (adListener != null)
                            adListener.onInterstitialLoad(interstitialAd);

                        statusInter = Type_Load_Success;

                        interstitialAd.setOnPaidEventListener(adValue -> {
                            Log.e(TAG, "setOnPaidEventListener id " + interstitialAd.getAdUnitId());
                            QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, interstitialAd.getAdUnitId(), interstitialAd.getResponseInfo().getMediationAdapterClassName(), AdType.INTERSTITIAL);

                        });

                        interstitialAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                            @Override
                            public void onAdImpression() {
                                super.onAdImpression();

                                Log.e(TAG, "loadSplashOpenAndInter loadInterstitial ==> onAdImpression");
                                Log.e(TAG, "loadSplashOpenAndInter loadInterstitial ==> onAdImpression ID: " + interstitialAd.getAdUnitId());

                            }
                        });




                        splashAdInter = interstitialAd;
                    }

                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                        Log.i(TAG, loadAdError.getMessage());
                        statusInter = Type_Load_Fail;
                        splashAdInter = null;

                        if (statusOpen == Type_Load_Fail) {
                            if (adListener != null && !isAppOpenShowed) {
                                isAppOpenShowed = true;
                                adListener.onNextAction();
                            }
                        }
                    }
                });

        AppOpenAd.load(myApplication, idOpen, getAdRequest(), loadCallbackOpen);
        currentTime = System.currentTimeMillis();
    }

    public void loadAndShowSplashAds(final String aId) {
        loadAndShowSplashAds(aId, 0);
    }

    public void loadAndShowSplashAds(final String adId, long delay) {
        isTimeout = false;
        enableScreenContentCallback = true;
        if (currentActivity != null && AppPurchase.getInstance().isPurchased(currentActivity)) {
            if (fullScreenContentCallback != null && enableScreenContentCallback) {
                (new Handler()).postDelayed(() -> fullScreenContentCallback.onAdDismissedFullScreenContent(), delay);
            }
            return;
        }
        loadCallback = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                Log.d(TAG, "onAppOpenAdLoaded: splash");


                Log.e(TAG, "loadAndShowSplashAds onAdImpression: splash");
                Log.e(TAG, "loadAndShowSplashAds onAdImpression: splash ID "+appOpenAd.getAdUnitId());

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                timeoutHandler.removeCallbacks(runnableTimeout);

                if (isTimeout) {
                    Log.e(TAG, "onAppOpenAdLoaded: splash timeout");
                } else {
                    AppOpenManager.this.splashAd = appOpenAd;
                    splashLoadTime = new Date().getTime();

                    appOpenAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                        @Override
                        public void onAdImpression() {
                            super.onAdImpression();


                        }
                    });

                    (new Handler()).postDelayed(() -> showAdIfAvailable(true), delay);
                }
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                Log.e(TAG, "onAppOpenAdFailedToLoad: splash " + loadAdError.getMessage());
                if (isTimeout) {
                    Log.e(TAG, "onAdFailedToLoad: splash timeout");
                    return;
                }
                if (fullScreenContentCallback != null && enableScreenContentCallback) {
                    (new Handler()).postDelayed(() -> fullScreenContentCallback.onAdDismissedFullScreenContent(), delay);
                    enableScreenContentCallback = false;
                }
            }
        };
        AdRequest request = getAdRequest();
        AppOpenAd.load(myApplication, splashAdId, request, loadCallback);

        if (splashTimeout > 0) {
            timeoutHandler = new Handler();
            timeoutHandler.postDelayed(runnableTimeout, splashTimeout);
        }
    }

    Runnable runnableTimeout = () -> {
        Log.e(TAG, "timeout load ad ");
        isTimeout = true;
        enableScreenContentCallback = false;
        if (fullScreenContentCallback != null) {
            fullScreenContentCallback.onAdDismissedFullScreenContent();
        }
    };

    public void loadAdOpenSplash2id(Class splashActivity, Activity activity, String idOpenHigh, String idOpenAll, int timeOutOpen, AdCallback adListener) {
        if (AppPurchase.getInstance().isPurchased(activity)) {
            if (adListener != null) {
                adListener.onNextAction();
            }
            return;
        }

        statusHigh = Type_Loading;
        statusAll = Type_Loading;
        isAppOpenShowed = false;

        Runnable actionTimeOut = () -> {
            Log.d("AppOpenSplash", "getAdSplash time out");
            adListener.onNextAction();
            isShowingAd = false;
        };
        Handler handleTimeOut = new Handler();
        handleTimeOut.postDelayed(actionTimeOut, timeOutOpen);
        AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenHigh, timeOutOpen);

        AppOpenAd.load(activity, idOpenHigh, getAdRequest(), new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                super.onAdFailedToLoad(loadAdError);
                statusHigh = Type_Load_Fail;
                if (statusAll == Type_Load_Success && !isAppOpenShowed && splashAdAll != null) {
                    Log.d("AppOpenSplash", "onAdFailedToLoad: High");
                    AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenAll, timeOutOpen);
                    splashAdAll.show(activity);
                }

                if (statusAll == Type_Load_Fail || statusAll == Type_Show_Fail) {
                    Log.d("AppOpenSplash", "onAdFailedToHigh: High");
                    if (adListener != null && !isAppOpenShowed) {
                        adListener.onNextAction();
                    }
                    handleTimeOut.removeCallbacks(actionTimeOut);
                }
            }

            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                super.onAdLoaded(appOpenAd);

                Log.e(TAG, "loadAdOpenSplash2id onAdImpression");
                Log.e(TAG, "loadAdOpenSplash2id onAdImpression ID : " + appOpenAd.getAdUnitId());

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                handleTimeOut.removeCallbacks(actionTimeOut);
                if (adListener != null) {
                    adListener.onAdLoadedHigh();
                }

                splashAdHigh = appOpenAd;
                statusHigh = Type_Load_Success;

                if (!isAppOpenShowed) {
                    splashAdHigh.show(activity);
                    Log.d("AppOpenSplash", "show High");
                }

                splashAdHigh.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        disableAdResumeByClickAction = true;
                        if (adListener != null) {
                            adListener.onAdClickedHigh();
                        }
                    }

                    @Override
                    public void onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent();
                        isAppResumeClose = true;
                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;
                        if (adListener != null) {
                            adListener.onNextAction();
                            Log.d("AppOpenSplash", "onAdDismissedFullScreenContent: vao 1");
                        }
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        super.onAdFailedToShowFullScreenContent(adError);
                        if (statusAll == Type_Load_Success && splashAdAll != null && statusHigh != Type_Load_Success) {
                            AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenAll, timeOutOpen);
                            splashAdAll.show(activity);
                            Log.d("AppOpenSplash", "onAdFailedToShowFullScreenContent show All");
                        }
                        timeRemaining = timeOutOpen - (System.currentTimeMillis() - currentTime);
                        statusHigh = Type_Show_Fail;
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        isAppOpenShowed = true;
                        statusHigh = Type_Show_Success;


                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent();
                    }
                });
            }
        });

        AppOpenAd.load(activity, idOpenAll, getAdRequest(), new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                super.onAdFailedToLoad(loadAdError);
                statusAll = Type_Load_Fail;
                if (statusHigh == Type_Load_Fail || statusHigh == Type_Show_Fail) {
                    Log.d("AppOpenSplash", "onAdFailedToLoad: All");
                    if (adListener != null && !isAppOpenShowed) {
                        adListener.onNextAction();
                    }
                    handleTimeOut.removeCallbacks(actionTimeOut);
                }
            }

            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                super.onAdLoaded(appOpenAd);

                Log.e(TAG, "loadAdOpenSplash2id All onAdImpression");
                Log.e(TAG, "loadAdOpenSplash2id All onAdImpression ID : " + appOpenAd.getAdUnitId());

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                handleTimeOut.removeCallbacks(actionTimeOut);
                if (adListener != null) {
                    adListener.onAdLoadedAll();
                }


                splashAdAll = appOpenAd;
                statusAll = Type_Load_Success;

                if (!isAppOpenShowed && (statusHigh == Type_Load_Fail || statusHigh == Type_Show_Fail)) {
                    AppOpenManager.getInstance().setSplashActivity(splashActivity, idOpenAll, timeOutOpen);
                    splashAdAll.show(activity);
                    Log.d("AppOpenSplash", "show All");
                }

                splashAdAll.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override
                    public void onAdClicked() {
                        super.onAdClicked();
                        disableAdResumeByClickAction = true;
                        if (adListener != null) {
                            adListener.onAdClickedAll();
                        }
                    }

                    @Override
                    public void onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent();
                        isAppResumeClose = true;
                        Admob.getInstance().savedTime = System.currentTimeMillis();
                        Admob.getInstance().currentClicked = 0;
                        if (adListener != null) {
                            adListener.onNextAction();
                            Log.d("AppOpenSplash", "onAdDismissedFullScreenContent: vao 2");
                        }
                    }

                    @Override
                    public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                        super.onAdFailedToShowFullScreenContent(adError);
                        if (statusHigh == Type_Load_Fail) {
                            if (timerListenInter == null) {
                                timerListenInter = new CountDownTimer(timeRemaining, 1000) {
                                    @Override
                                    public void onTick(long l) {
                                        if (isAppOpenShowed) {
                                            cancel();
                                        }
                                    }

                                    @Override
                                    public void onFinish() {
                                        if (adListener != null && !isAppOpenShowed) {
                                            if (statusAll != Type_Load_Success && (statusHigh == Type_Load_Fail || statusHigh == Type_Show_Fail)) {
                                                adListener.onNextAction();
                                                Log.d("AppOpenSplash", "onAdFailedToShowFullScreenContentAll: vao 2");
                                            }
                                        }
                                    }
                                }.start();
                            }
                        }
                        statusAll = Type_Show_Fail;
                    }

                    @Override
                    public void onAdImpression() {
                        super.onAdImpression();
                        isAppOpenShowed = true;
                        statusAll = Type_Load_Success;



                    }

                    @Override
                    public void onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent();
                    }
                });
            }
        });
    }

    public void onCheckShowAppOpenSplashWhenFail(AppCompatActivity activity, AdCallback callback, int timeDelay) {
        new Handler(activity.getMainLooper()).postDelayed(() -> {
            if (!isAppOpenShowed) {
                if (splashAdHigh != null && (statusHigh == Type_Load_Fail || statusHigh == Type_Show_Fail)) {
                    splashAd = splashAdHigh;
                    showAppOpenSplash(activity, callback);
                    Log.d("AppOpenSplash", "onCheckShowAppOpenSplashWhenFail: vao 1");
                } else if (splashAdAll != null && (statusAll == Type_Load_Fail || statusAll == Type_Show_Fail)) {
                    splashAd = splashAdAll;
                    showAppOpenSplash(activity, callback);
                    Log.d("AppOpenSplash", "onCheckShowAppOpenSplashWhenFail: vao 2");
                }
            }
        }, timeDelay);
    }

    public void showAppOpenSplash(Context context, AdCallback adCallback) {
        Log.d("llllllll", "splashAd null: vao 2");

        if (splashAd == null) {
            adCallback.onNextAction();
            Log.d("llllllll Failed", "splashAd null: vao 2");
            return;
        }
        dialogSplash = null;
        try {
            dialogSplash = new PrepareLoadingAdsDialog(currentActivity);
            try {
                dialogSplash.show();
            } catch (Exception e) {
                if (fullScreenContentCallback != null && enableScreenContentCallback) {
                    fullScreenContentCallback.onAdDismissedFullScreenContent();
                }
                return;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        new Handler().postDelayed(() -> {
            splashAd.setFullScreenContentCallback(
                    new FullScreenContentCallback() {
                        @Override
                        public void onAdDismissedFullScreenContent() {
                            adCallback.onNextAction();
                            isAppOpenShowed = false;
                            adCallback.onAdClosed();

                            if (dialogSplash != null && !AppOpenManager.this.currentActivity.isDestroyed()) {
                                try {
                                    dialogSplash.dismiss();
                                } catch (Exception var1) {
                                    var1.printStackTrace();
                                }
                            }
                        }

                        @Override
                        public void onAdFailedToShowFullScreenContent(AdError adError) {
                            adCallback.onAdFailedToShow(adError);
                            adCallback.onNextAction();
                            isAppOpenShowed = false;
                            if (dialogSplash != null && !AppOpenManager.this.currentActivity.isDestroyed()) {
                                try {
                                    dialogSplash.dismiss();
                                } catch (Exception var1) {
                                    var1.printStackTrace();
                                }
                            }
                        }

                        @Override
                        public void onAdShowedFullScreenContent() {
                            adCallback.onAdImpression();
                            isAppOpenShowed = true;
                        }

                        @Override
                        public void onAdClicked() {
                            super.onAdClicked();
                            QtonzLogEventManager.logClickAdsEvent(context, splashAdId);
                            adCallback.onAdClicked();
                        }
                    });

            splashAd.show(currentActivity);
        }, 800);
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    public void onResume() {
        if (!isInitialized) {
            Log.d(TAG, "onResume: app resume is isInitialized");
            return;
        }

        if (!isAppResumeEnabled) {
            Log.d(TAG, "onResume: app resume is disabled");
            return;
        }

        if (isInterstitialShowing) {
            Log.d(TAG, "onResume: interstitial is showing");
            return;
        }

        if (disableAdResumeByClickAction) {
            Log.d(TAG, "onResume:ad resume disable ad by action");
            disableAdResumeByClickAction = false;
            return;
        }

        if (splashActivity != null && splashActivity.getName().equals(currentActivity.getClass().getName())) {
            String adId = splashAdId;
            if (adId == null) {
                Log.e(TAG, "splash ad id must not be null");
            }
            Log.d(TAG, "onStart: load and show splash ads");
            loadAndShowSplashAds(adId);
            return;
        }

        Log.d(TAG, "onStart: show resume ads :" + currentActivity.getClass().getName());
        showAdIfAvailable(false);
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    public void onStop() {
        Log.d(TAG, "onStop: app stop");
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    public void onPause() {
        Log.d(TAG, "onPause");
    }

    private void dismissDialogLoading() {
        if (dialog != null && dialog.isShowing()) {
            try {
                dialog.dismiss();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public void loadOpenAppAdSplash(Context context, String idResumeSplash, final long timeDelay, long timeOut, final boolean isShowAdIfReady, AdCallback adCallback) {
        Log.e(TAG, "loadOpenAppAdSplash: ");

        if (AppPurchase.getInstance().isPurchased(context)) {
            Log.e(TAG, "loadOpenAppAdSplash: isPurchase");
            if (adCallback != null) {
                adCallback.onNextAction();
            }
            return;
        }

        this.splashAdId = idResumeSplash;
        if (!this.isNetworkConnected(context)) {
            Log.e(TAG, "loadOpenAppAdSplash: isNetworkConnected not ");
            (new Handler()).postDelayed(() -> {
                adCallback.onNextAction();
                adCallback.onAdFailedToLoad(null);
            }, timeDelay);
        } else {
            Log.e(TAG, "loadOpenAppAdSplash: isNetworkConnected");
            final long currentTimeMillis = System.currentTimeMillis();
            final Runnable timeOutRunnable = () -> {
                adCallback.onNextAction();
                isShowingAd = false;
            };
            final Handler handler = new Handler();
            handler.postDelayed(timeOutRunnable, timeOut);

            AdRequest adRequest = this.getAdRequest();
            String adUnitId = this.splashAdId;
            AppOpenAd.AppOpenAdLoadCallback appOpenAdLoadCallback = new AppOpenAd.AppOpenAdLoadCallback() {
                public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                    super.onAdFailedToLoad(loadAdError);
                    Log.e(TAG, "loadOpenAppAdSplash: onAdFailedToLoad" + loadAdError.getMessage());
                    try {
                        if (handler != null) {
                            Log.e(TAG, "loadOpenAppAdSplash: handler not null");
                            handler.removeCallbacks(timeOutRunnable);
                        }
                        if (adCallback != null) {
                            Log.e(TAG, "loadOpenAppAdSplash: adCallback not null");
                            adCallback.onAdFailedToLoad(loadAdError);
                            adCallback.onNextAction();
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "loadOpenAppAdSplash: Exception" + e.getMessage());
                    }
                }

                public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                    super.onAdLoaded(appOpenAd);
                    Log.e(TAG, "loadOpenAppAdSplash: onAdLoaded");


                    Log.e(TAG, "loadOpenAppAdSplash onAdImpression");
                    Log.e(TAG, "loadOpenAppAdSplash onAdImpression ID : " + appOpenAd.getAdUnitId());

                    appOpenAd.setOnPaidEventListener((adValue) -> {
                        QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                    });
                    handler.removeCallbacks(timeOutRunnable);
                    AppOpenManager.this.splashAd = appOpenAd;



                    appOpenAd.setFullScreenContentCallback(new FullScreenContentCallback() {
                        @Override
                        public void onAdImpression() {
                            super.onAdImpression();

                        }
                    });

                    Log.e(TAG, "loadOpenAppAdSplash: isShowAdIfReady -> " + isShowAdIfReady);
                    if (isShowAdIfReady) {
                        Log.e(TAG, "loadOpenAppAdSplash: isShowAdIfReady" + isShowAdIfReady);

                        long elapsedTime = System.currentTimeMillis() - currentTimeMillis;
                        if (elapsedTime >= timeDelay) {
                            elapsedTime = 0L;
                        }

                        Handler handler1 = new Handler();
                        Context appOpenAdContext = context;
                        Runnable showAppOpenSplashRunnable = () -> AppOpenManager.this.showAppOpenSplash(appOpenAdContext, adCallback);
                        handler1.postDelayed(showAppOpenSplashRunnable, elapsedTime);
                    } else {
                        Log.e(TAG, "loadOpenAppAdSplash: isShowAdIfReady else" + isShowAdIfReady);
                        adCallback.onAdSplashReady();
                    }
                }
            };

            AppOpenAd.load(context, adUnitId, adRequest, appOpenAdLoadCallback);
        }
    }


//    public void loadOpenAppAdSplashFloor(final Context context, String highId,String normalId, final boolean isShowAdIfReady, final long timeDelay, long timeOut, final AdCallback adCallback) {
//
//        if (AppPurchase.getInstance().isPurchased(context)) {
//            Log.e(TAG, "loadOpenAppAdSplash: isPurchase");
//            if (adCallback != null) {
//                adCallback.onNextAction();
//            }
//            return;
//        }
//
//
//        if (!this.isNetworkConnected(context)) {
//            (new Handler()).postDelayed(() -> {
//                adCallback.onNextAction();
//                adCallback.onAdFailedToLoad(null);
//            }, timeDelay);
//
//        } else {
//            Log.e("AppOpenManager", "load ID size:" + highId);
//            final long currentTimeMillis = System.currentTimeMillis();
////            if (listIDResume == null || listIDResume.size() < 1) {
////                adCallback.onAdFailedToLoad(null);
////                adCallback.onNextAction();
////                return;
////            }
//
//            final Runnable timeOutRunnable = () -> {
//                adCallback.onNextAction();
//                isShowingAd = false;
//            };
//
//            final Handler handler = new Handler();
//            handler.postDelayed(timeOutRunnable, timeOut);
//
//            Log.e("AppOpenManager", "load ID :" + listIDResume.get(0));
//
//            AdRequest adRequest = this.getAdRequest();
//            AppOpenAd.AppOpenAdLoadCallback appOpenAdLoadCallback = new AppOpenAd.AppOpenAdLoadCallback() {
//                public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
//                    super.onAdFailedToLoad(loadAdError);
//
//                    Log.e("AppOpenManager", "loadOpenAppAdSplashFloor : onAdFailedToLoad " + loadAdError.getMessage());
//
//                    listIDResume.remove(0);
//                    Log.e("AppOpenManager", "loadOpenAppAdSplashFloor : listIDResume " + listIDResume.size());
//                    if (listIDResume.isEmpty()) {
//                        try {
//                            if (handler != null) {
//                                Log.e(TAG, "AppOpenManager: handler not null");
//                                handler.removeCallbacks(timeOutRunnable);
//                            }
//                        } catch (Exception e) {
//                            Log.e(TAG, "AppOpenManager: Exception" + e.getMessage());
//                        }
//
//                        Log.e("AppOpenManager", "loadOpenAppAdSplashFloor : onAdFailedToLoad  if " );
//                        adCallback.onAdFailedToLoad(null);
//                        adCallback.onNextAction();
//                    } else {
//                        Log.e("AppOpenManager", "loadOpenAppAdSplashFloor : onAdFailedToLoad  else " );
//                        AppOpenManager.this.loadOpenAppAdSplashFloor(context, listIDResume, isShowAdIfReady, timeDelay, timeOut, adCallback);
//                    }
//                }
//
//                public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
//                    super.onAdLoaded(appOpenAd);
//                    Log.e("AppOpenManager", "loadOpenAppAdSplashFloor : onAdLoaded");
//
//                    appOpenAd.setOnPaidEventListener((adValue) -> {
//                        QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
//                    });
//
//                    AppOpenManager.this.splashAd = appOpenAd;
//                    Log.e(TAG, "loadOpenAppAdSplashFloor onAdImpression");
//                    Log.e(TAG, "loadOpenAppAdSplashFloor onAdImpression ID : " + appOpenAd.getAdUnitId());
//
//
//                    Log.e("AppOpenManager", "loadOpenAppAdSplashFloor : onAdLoaded" + isShowAdIfReady);
//                    if (isShowAdIfReady) {
//                        long elapsedTime = System.currentTimeMillis() - currentTimeMillis;
//                        if (elapsedTime >= timeDelay) {
//                            elapsedTime = 0L;
//                        }
//
//                        Handler handler1 = new Handler();
//                        Context appOpenAdContext = context;
//                        Runnable showAppOpenSplashRunnable = () -> AppOpenManager.this.showAppOpenSplash(appOpenAdContext, adCallback);
//                        handler1.postDelayed(showAppOpenSplashRunnable, elapsedTime);
//
//                        AppOpenManager.this.showAppOpenSplash(context, adCallback);
//                    } else {
//                        adCallback.onAdSplashReady();
//                    }
//                }
//            };
//            AppOpenAd.load(context, listIDResume.get(0), adRequest, appOpenAdLoadCallback);
//        }
//    }

public void loadOpenAppAdSplashFloor(final Context context, String highId, String normalId, final boolean isShowAdIfReady, final long timeDelay, long timeOut, final AdCallback adCallback) {
    if (AppPurchase.getInstance().isPurchased(context)) {
        Log.e(TAG, "loadOpenAppAdSplash: isPurchase");
        if (adCallback != null) {
            adCallback.onNextAction();
            adCallback.onAdClosed();
        }
        return;
    }

    if (!this.isNetworkConnected(context)) {
        if (adCallback != null) {
            // Call immediately to avoid unnecessary delay
            adCallback.onNextAction();
            adCallback.onAdFailedToLoad(null);
        }
        return;
    }

    // Use a single Handler for timeouts
    final Handler handler = new Handler(Looper.getMainLooper());
    loadAdWithId(context, highId, isShowAdIfReady, timeDelay, timeOut, adCallback, handler, normalId);
}

    private void loadAdWithId(final Context context, String adId, boolean isShowAdIfReady, long timeDelay, long timeOut, AdCallback adCallback, Handler handler, String fallbackId) {
        Log.e("AppOpenManager", "load ID: " + adId);
        final long currentTimeMillis = System.currentTimeMillis();

        // Create timeout runnable specific to this ad attempt
        final Runnable timeOutRunnable = () -> {
            Log.e("AppOpenManager", "Timeout for ad ID: " + adId);
            adCallback.onNextAction();
            isShowingAd = false;
        };

        // Schedule timeout
        handler.postDelayed(timeOutRunnable, timeOut);

        AdRequest adRequest = this.getAdRequest();
        AppOpenAd.AppOpenAdLoadCallback appOpenAdLoadCallback = new AppOpenAd.AppOpenAdLoadCallback() {
            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                super.onAdFailedToLoad(loadAdError);
                Log.e("AppOpenManager", "loadOpenAppAdSplashFloor: onAdFailedToLoad for " + adId + ": " + loadAdError.getMessage());

                // Cancel the current timeout
                handler.removeCallbacks(timeOutRunnable);

                if (fallbackId != null) {
                    // Try the fallback ID (normalId)
                    Log.e("AppOpenManager", "Trying fallback ID: " + fallbackId);
                    loadAdWithId(context, fallbackId, isShowAdIfReady, timeDelay, timeOut, adCallback, handler, null);
                } else {
                    // No more IDs to try
                    Log.e("AppOpenManager", "No more ad IDs to try");
                    adCallback.onAdFailedToLoad(loadAdError); // Pass actual error for debugging
                    adCallback.onNextAction();
                }
            }

            @Override
            public void onAdLoaded(@NonNull AppOpenAd appOpenAd) {
                super.onAdLoaded(appOpenAd);
                Log.e("AppOpenManager", "loadOpenAppAdSplashFloor: onAdLoaded for " + adId);

                // Cancel timeout on success
                handler.removeCallbacks(timeOutRunnable);

                appOpenAd.setOnPaidEventListener(adValue -> {
                    QtonzAppFlyerLogEventManager.sendAdRevenueToAppsFlyer(adValue, appOpenAd.getAdUnitId(), appOpenAd.getResponseInfo().getMediationAdapterClassName(), AdType.APP_OPEN);
                });

                AppOpenManager.this.splashAd = appOpenAd;
                Log.e(TAG, "loadOpenAppAdSplashFloor onAdImpression ID: " + appOpenAd.getAdUnitId());

                if (isShowAdIfReady) {
                    long elapsedTime = System.currentTimeMillis() - currentTimeMillis;
                    long remainingDelay = Math.max(0, timeDelay - elapsedTime);
                    Log.e("AppOpenManager", "Scheduling showAppOpenSplash with delay: " + remainingDelay);
                    handler.postDelayed(() -> {
                        if (!isShowingAd) {
                            Log.e("AppOpenManager", "Showing ad for ID: " + adId);
                            AppOpenManager.this.showAppOpenSplash(context, adCallback);
                        } else {
                            Log.e("AppOpenManager", "Ad already showing, skipping for ID: " + adId);
                        }
                    }, remainingDelay);
                } else {
                    adCallback.onAdSplashReady();
                }
            }
        };

        AppOpenAd.load(context, adId, adRequest, appOpenAdLoadCallback);
    }
    public void onCheckShowSplashWhenFail(final AppCompatActivity activity, final AdCallback callback, int timeDelay) {
        (new Handler(activity.getMainLooper())).postDelayed(() -> {
            if (AppOpenManager.this.splashAd != null && !AppOpenManager.isShowingAd) {
                Log.e("AppOpenManager", "show ad splash when show fail in background");
                AppOpenManager.getInstance().showAppOpenSplash(activity, callback);
            }
        }, timeDelay);
    }

    private boolean isNetworkConnected(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        return cm.getActiveNetworkInfo() != null && cm.getActiveNetworkInfo().isConnected();
    }
}