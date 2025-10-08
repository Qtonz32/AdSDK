package com.ads.qtonz.event;

//import static com.appsflyer.internal.AFf1zSDK.AFInAppEventType;

import static com.ads.qtonz.event.QtonzAdjust.AD_REVENUE_ADMOB;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;

import com.adjust.sdk.Adjust;
import com.adjust.sdk.AdjustAdRevenue;
import com.adjust.sdk.AdjustEvent;
import com.ads.qtonz.ads.QtonzAd;
import com.ads.qtonz.config.QtonzAdConfig;
import com.ads.qtonz.funtion.AdType;
import com.ads.qtonz.util.AppUtil;
import com.ads.qtonz.util.SharePreferenceUtils;
import com.applovin.mediation.MaxAd;
//import com.appsflyer.AFAdRevenueData;
//import com.appsflyer.AFInAppEventParameterName;
//import com.appsflyer.AdRevenueScheme;
//import com.appsflyer.AppsFlyerLib;
//import com.appsflyer.MediationNetwork;

import com.appsflyer.AFAdRevenueData;
import com.appsflyer.AdRevenueScheme;
import com.appsflyer.AppsFlyerLib;
import com.appsflyer.MediationNetwork;
import com.facebook.appevents.AppEventsLogger;
import com.google.android.gms.ads.AdValue;
import com.google.android.gms.ads.AdapterResponseInfo;
import com.google.firebase.analytics.FirebaseAnalytics;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class QtonzAppFlyerLogEventManager {

    private static final String TAG = "AppFlayerLog";
    public static boolean enableAppsFlayer = false;


/*
    private static void logEventWithAds(Context context, float revenue, int precision, String adUnitId, String network, int mediationProvider, AdType adType) {

        AFAdRevenueData adRevenueData = new AFAdRevenueData(
                network,       // monetizationNetwork
                MediationNetwork.GOOGLE_ADMOB, // mediationNetwork
                "USD",           // currencyIso4217Code
                revenue / 1000000.0       // revenue
        );

        Log.e("AppsFlyer", "QtonzLog --> adRevenueData --> " + new Gson().toJson(adRevenueData));

        Map<String, Object> additionalParameters = new HashMap<>();
        additionalParameters.put(AdRevenueScheme.COUNTRY, "US");
        additionalParameters.put(AdRevenueScheme.AD_UNIT, adUnitId);
        additionalParameters.put(AdRevenueScheme.AD_TYPE, adType.name());
        additionalParameters.put(AdRevenueScheme.PLACEMENT, "place");


        AppsFlyerLib.getInstance().logAdRevenue(adRevenueData, additionalParameters);

    }

*/
    public static void sendAdRevenueToAppsFlyer(AdValue adValue, String adUnitId, String mediationAdapterClassName, AdType adType) {
        String appsFlyerToken = QtonzAd.getInstance().adConfig.getAppFlayerToken();
        if (appsFlyerToken == null ) {
            Log.e("AppsFlyer", "AppsFlyer not initialized or token missing. Skipping ad revenue tracking.");
            return;
        }

        double valueMicros = adValue.getValueMicros() / 1000000.0d;
        String monetizationNetwork = mediationAdapterClassName != null ? mediationAdapterClassName : null;
        if (monetizationNetwork == null) {
            monetizationNetwork = "";
        }

        AFAdRevenueData aFAdRevenueData = new AFAdRevenueData(monetizationNetwork, MediationNetwork.GOOGLE_ADMOB, "USD", valueMicros);
        LinkedHashMap<String, Object> linkedHashMap = new LinkedHashMap();
        linkedHashMap.put(AdRevenueScheme.AD_UNIT, adUnitId);
        linkedHashMap.put("ad_type", adType.name());
        linkedHashMap.put("placement", "place");
        AppsFlyerLib.getInstance().logAdRevenue(aFAdRevenueData, linkedHashMap);

    }

    
/*
    private static final int MAX_RETRY_ATTEMPTS = 3;

    public static void sendAdRevenueToAppsFlyer(AdValue adValue, String adUnitId, String mediationAdapterClassName, AdType adType) {
        if (QtonzAd.getInstance().adConfig.getAppFlayerToken() != null) {
            double revenue = adValue.getValueMicros() / 1000000.0; // Convert micros to dollars

            String monetizationNetwork = "AdMob"; // Default to AdMob
            MediationNetwork mediationNetwork = MediationNetwork.GOOGLE_ADMOB; // Default mediation network

            if (mediationAdapterClassName != null && mediationAdapterClassName.toLowerCase().contains("applovin")) {
                monetizationNetwork = "AppLovin";
                mediationNetwork = MediationNetwork.GOOGLE_ADMOB;
            }

            AFAdRevenueData adRevenueData = new AFAdRevenueData(
                    monetizationNetwork,
                    mediationNetwork,
                    "USD",
                    revenue
            );

            Map<String, Object> additionalParameters = new HashMap<>();
            additionalParameters.put(AdRevenueScheme.COUNTRY, "US");
            additionalParameters.put(AdRevenueScheme.AD_UNIT, adUnitId);
            additionalParameters.put(AdRevenueScheme.AD_TYPE, adType.name());
            additionalParameters.put(AdRevenueScheme.PLACEMENT, "place");

            try {
                AppsFlyerLib.getInstance().logAdRevenue(adRevenueData, additionalParameters);
                Log.e("AppsFlyer", "Ad revenue sent: " + revenue + " USD, AdUnit: " + adUnitId + ", Network: " + monetizationNetwork);
            } catch (Exception e) {
                Log.e("AppsFlyer", "Error sending ad revenue to AppsFlyer: " + e.getMessage());
                // Retry mechanism (can be improved with exponential backoff)
                for (int i = 0; i < MAX_RETRY_ATTEMPTS; i++) {
                    try {
                        Thread.sleep(1000); // Delay before retry
                        AppsFlyerLib.getInstance().logAdRevenue(adRevenueData, additionalParameters);
                        Log.e("AppsFlyer", "Ad revenue sent after retry: " + revenue + " USD, AdUnit: " + adUnitId);
                        break;
                    } catch (Exception retryException) {
                        Log.e("AppsFlyer", "Retry failed: " + retryException.getMessage());
                    }
                }
            }
        }
    }
*/



/*    public static void sendAdRevenueToAppsFlyer(AdValue adValue, String adUnitId, String mediationAdapterClassName, AdType adType) {
        if (QtonzAd.getInstance().adConfig.getAppFlayerToken() != null) {
            double revenue = adValue.getValueMicros() / 1000000.0; // Convert micros to dollars

            String monetizationNetwork = "AdMob"; // Default to AdMob
            MediationNetwork mediationNetwork = MediationNetwork.GOOGLE_ADMOB; // Default mediation network

            // Check if the ad is from AppLovin (mediated through AdMob)
            if (mediationAdapterClassName != null && mediationAdapterClassName.toLowerCase().contains("applovin")) {
                monetizationNetwork = "AppLovin";
                mediationNetwork = MediationNetwork.GOOGLE_ADMOB; // Still mediated via AdMob
            }

            AFAdRevenueData adRevenueData = new AFAdRevenueData(
                    monetizationNetwork,    // "AdMob" or "AppLovin"
                    mediationNetwork,       // MediationNetwork.GOOGLE_ADMOB
                    "USD",                  // currencyIso4217Code
                    revenue                 // revenue
            );
//
//            AFAdRevenueData adRevenueData = new AFAdRevenueData(
//                    network,                  // monetizationNetwork
//                    MediationNetwork.GOOGLE_ADMOB, // mediationNetwork (assuming AdMob mediation)
//                    "USD",                    // currencyIso4217Code
//                    revenue                   // revenue
//            );

            Map<String, Object> additionalParameters = new HashMap<>();
            additionalParameters.put(AdRevenueScheme.COUNTRY, "US");
            additionalParameters.put(AdRevenueScheme.AD_UNIT, adUnitId);
            additionalParameters.put(AdRevenueScheme.AD_TYPE, adType.name());
            additionalParameters.put(AdRevenueScheme.PLACEMENT, "place");

            AppsFlyerLib.getInstance().logAdRevenue(adRevenueData, additionalParameters);
            Log.e("AppsFlyer", "Ad revenue sent: " + revenue + " USD, AdUnit: " + adUnitId + ", Network: " + monetizationNetwork);
        }
    }*/
}
