//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.ads.qtonz.admob;

import android.app.Activity;
import android.content.Context;
import android.media.tv.AdRequest;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ads.qtonz.ads.QtonzAd;
import com.ads.qtonz.event.FirebaseAnalyticsUtil;
import com.ads.qtonz.funtion.UMPResultListener;
import com.google.ads.mediation.admob.AdMobAdapter;
//import com.google.ads.mediation.inmobi.InMobiConsent;
import com.google.android.ump.ConsentDebugSettings;
import com.google.android.ump.ConsentForm;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.FormError;
import com.google.android.ump.UserMessagingPlatform;
import com.google.firebase.analytics.FirebaseAnalytics;

import com.unity3d.ads.metadata.MetaData;
import com.vungle.ads.VunglePrivacySettings;
//import com.inmobi.sdk.InMobiSdk;
//import com.ironsource.mediationsdk.IronSource;
//import com.mbridge.msdk.videocommon.view.MyImageView;
//import com.unity3d.ads.metadata.MetaData;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.atomic.AtomicBoolean;

public class AdsConsentManager {
    private static String TAG = "AdsConsentManager";
    private ConsentInformation consentInformation;
    private Activity activity;
    private AtomicBoolean atomicBoolean;
    FirebaseAnalyticsUtil mFirebaseAnalytics;

    public AdsConsentManager(Activity activity) {
        this.atomicBoolean = new AtomicBoolean(false);
        this.activity = activity;
    }

    public static boolean getConsentResult(Context context) {
        String strr= context.getSharedPreferences(context.getPackageName() + "_preferences", 0).getString("IABTCF_PurposeConsents", "");
        String IABTCF_TCString= context.getSharedPreferences(context.getPackageName() + "_preferences", 0).getString("IABTCF_TCString", "");
        Log.d(TAG, "consentResult: " + strr);
        Log.d(TAG, "consentResult: IABTCF_TCString :" + IABTCF_TCString);
        return !strr.isEmpty() ? String.valueOf(strr.charAt(0)).equals("1") : true;
    }

    public void requestUMP(UMPResultListener umpResultListener) {

        this.requestUMP(Boolean.FALSE, "", Boolean.FALSE, umpResultListener);
    }
    private boolean isConsentFormShowing = false;

    public void requestUMP(Boolean enableDebug, String testDevice, Boolean resetData, UMPResultListener umpResultListener) {
        ConsentRequestParameters.Builder builder;
        builder = new ConsentRequestParameters.Builder();

        if (enableDebug) {
            builder.setConsentDebugSettings((new ConsentDebugSettings.Builder(this.activity))
                    .setDebugGeography(1)
                    .addTestDeviceHashedId(testDevice)
                    .build());
        }

        ConsentRequestParameters enableDebug2 = builder.setTagForUnderAgeOfConsent(false).build();
        this.consentInformation = UserMessagingPlatform.getConsentInformation(this.activity);

        if (resetData) {
            this.consentInformation.reset();
        }

        ConsentInformation.OnConsentInfoUpdateSuccessListener resetData1 = () -> {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(this.activity, (loadAndShowError) -> {
                if (loadAndShowError != null) {
                    Log.w(TAG, loadAndShowError.getMessage());

                    Bundle var6 = new Bundle();
                    var6.putInt("error_code", loadAndShowError.getErrorCode());
                    var6.putString("error_msg", loadAndShowError.getMessage());
                    mFirebaseAnalytics.logEventTracking(this.activity, "ump_consent_failed", var6);
                }

                if (consentInformation.isConsentFormAvailable() && !isConsentFormShowing) {
                    isConsentFormShowing = true; // Prevent showing the form again
                    Log.e(TAG, " --> 5");
                    loadConsentForm();
                }

                Bundle bundle = new Bundle();
                bundle.putBoolean("consent", getConsentResult(this.activity));
                mFirebaseAnalytics.logEventTracking(this.activity, "ump_consent_result", bundle);

                if (!this.atomicBoolean.getAndSet(true)) {
                    Log.e(TAG, " --> 1");
                    umpResultListener.onCheckUMPSuccess(getConsentResult(this.activity));
                    QtonzAd.getInstance().initAdsNetwork();
                }
            });
        };

        ConsentInformation.OnConsentInfoUpdateFailureListener var5 = (requestConsentError) -> {
            Log.w(TAG, requestConsentError.getMessage());
            Bundle bundle = new Bundle();
            bundle.putInt("error_code", requestConsentError.getErrorCode());
            bundle.putString("error_msg", requestConsentError.getMessage());
            FirebaseAnalyticsUtil.logEventTracking(this.activity, "ump_request_failed", bundle);

            if (!this.atomicBoolean.getAndSet(true)) {
                Log.e(TAG, " --> 2");
                umpResultListener.onCheckUMPSuccess(getConsentResult(this.activity));
                QtonzAd.getInstance().initAdsNetwork();
            }
        };

        consentInformation.requestConsentInfoUpdate(activity, enableDebug2, resetData1, var5);
        if (this.consentInformation.canRequestAds() && !this.atomicBoolean.getAndSet(true)) {
            Log.e(TAG, " --> 3");
            umpResultListener.onCheckUMPSuccess(getConsentResult(this.activity));
            QtonzAd.getInstance().initAdsNetwork();
        }
    }

    public void loadConsentForm() {
        Log.e(TAG, " --> 6");
        UserMessagingPlatform.loadConsentForm(
                activity,
                new UserMessagingPlatform.OnConsentFormLoadSuccessListener() {
                    @Override
                    public void onConsentFormLoadSuccess(@NonNull ConsentForm consentForm) {
                        consentForm.show(activity, new ConsentForm.OnConsentFormDismissedListener() {
                            @Override
                            public void onConsentFormDismissed(@Nullable FormError formError) {
                                if (consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED) {
                                    // Enable Google Analytics
                                    FirebaseAnalytics.getInstance(activity).setAnalyticsCollectionEnabled(true);
                                    FirebaseAnalytics analytics = FirebaseAnalytics.getInstance(activity);
                                    analytics.setUserProperty("ad_personalization", "granted");
                                    analytics.setUserProperty("ad_user_data", "granted");

                                    // Update other networks (InMobi, IronSource, etc.)
                                    updateAdNetworksConsent();
                                } else {
                                    Log.e("GDPR", "Consent not obtained.");
                                    // Disable Google Analytics
                                    FirebaseAnalytics.getInstance(activity).setAnalyticsCollectionEnabled(false);
                                }
                                isConsentFormShowing = false; // Reset flag when the form is dismissed
                            }
                        });
                    }
                },
                new UserMessagingPlatform.OnConsentFormLoadFailureListener() {
                    @Override
                    public void onConsentFormLoadFailure(FormError formError) {
                        Log.e("GDPR", "Error loading consent form: " + formError.getMessage());
                        isConsentFormShowing = false; // Reset flag on failure
                    }
                }
        );
    }


    private void updateAdNetworksConsent() {

        if (consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED) {
            VunglePrivacySettings.setGDPRStatus(true, "v1.0.0");
            MetaData gdprMetaData = new MetaData(activity);
            gdprMetaData.set("gdpr.consent", true);
            gdprMetaData.commit();
            Log.d(TAG, "Unity Ads GDPR consent updated");

            // **CCPA Consent**
            MetaData ccpaMetaData = new MetaData(activity);
            ccpaMetaData.set("privacy.consent", true);
            ccpaMetaData.commit();
            Log.d(TAG, "Unity Ads CCPA consent updated");

        } else {
            VunglePrivacySettings.setGDPRStatus(false, "v1.0.0");
            MetaData gdprMetaData = new MetaData(activity);
            gdprMetaData.set("gdpr.consent", false);
            gdprMetaData.commit();
            Log.d(TAG, "Unity Ads GDPR consent removed");

            // **CCPA Consent**
            MetaData ccpaMetaData = new MetaData(activity);
            ccpaMetaData.set("privacy.consent", false);
            ccpaMetaData.commit();
            Log.d(TAG, "Unity Ads CCPA consent removed");
        }

        // Uncomment and update for other networks
        // **Unity Ads Consent**
        MetaData gdprMetaData = new MetaData(activity);
        gdprMetaData.set("gdpr.consent", consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED);
        gdprMetaData.commit();
        Log.d(TAG, "Unity Ads GDPR consent updated");

        // **InMobi Consent**
    /*
    try {
        JSONObject consentObject = new JSONObject();
        consentObject.put(InMobiSdk.IM_GDPR_CONSENT_AVAILABLE, true);
        consentObject.put("gdpr", consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED ? "1" : "0");
        InMobiConsent.updateGDPRConsent(consentObject);
        Log.d(TAG, "InMobi GDPR consent updated");

        // **IronSource Consent**
        IronSource.setConsent(consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED);
        Log.d(TAG, "IronSource GDPR consent updated");

    } catch (JSONException e) {
        Log.e(TAG, "Error updating ad networks consent", e);
    }
    */
    }


/*    private void updateAdNetworksConsent() {

        if (consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED) {
            VunglePrivacySettings.setGDPRStatus(true, "v1.0.0");
        } else {
            VunglePrivacySettings.setGDPRStatus(false, "v1.0.0");
        }



        // **Unity Ads Consent**
        MetaData gdprMetaData = new MetaData(activity);
        gdprMetaData.set("gdpr.consent", consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED);
        gdprMetaData.commit();
        Log.d(TAG, "Unity Ads GDPR consent updated");

  *//*      try {
            // **InMobi Consent**
            JSONObject consentObject = new JSONObject();
            consentObject.put(InMobiSdk.IM_GDPR_CONSENT_AVAILABLE, true);
            consentObject.put("gdpr", consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED ? "1" : "0");
            InMobiConsent.updateGDPRConsent(consentObject);
            Log.d(TAG, "InMobi GDPR consent updated");

            // **IronSource Consent**
            IronSource.setConsent(consentInformation.getConsentStatus() == ConsentInformation.ConsentStatus.OBTAINED);
            Log.d(TAG, "IronSource GDPR consent updated");




        } catch (JSONException e) {
            Log.e(TAG, "Error updating ad networks consent", e);
        }*//*
    }*/


    public void showPrivacyOption(Activity activity, UMPResultListener umpResultListener) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity, (formError) -> {
            if (formError != null) {
                Log.w(TAG, formError.getMessage());
                Bundle formError1;
                formError1 = new Bundle();
                FirebaseAnalyticsUtil.logEventTracking(activity, "ump_consent_failed", formError1);
            }

            if (getConsentResult(activity)) {
                QtonzAd.getInstance().initAdsNetwork();
            }



            Bundle bundle = new Bundle();
            bundle.putBoolean("consent", getConsentResult(activity));
            FirebaseAnalyticsUtil.logEventTracking(activity, "ump_consent_result", bundle);
            umpResultListener.onCheckUMPSuccess(getConsentResult(activity));
        });
    }
}
