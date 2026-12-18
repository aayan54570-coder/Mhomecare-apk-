package com.example.localization

data class AppStrings(
    val isHindi: Boolean
) {
    fun t(en: String, hi: String): String = if (isHindi) hi else en

    val appName = "AMhomecare"
    val tagline get() = t("Trusted Home Technicians, On Time", "विश्वसनीय होम टेक्नीशियन, समय पर")
    val services get() = t("Services", "सेवाएं")
    val bookings get() = t("Bookings", "बुकिंग")
    val profile get() = t("Profile", "प्रोफ़ाइल")
    val jobs get() = t("Jobs", "काम")
    val subscription get() = t("Plan", "सब्सक्रिप्शन")
    val earnings get() = t("Earnings", "कमाई")
    val dashboard get() = t("Dashboard", "डैशबोर्ड")
    val techTeam get() = t("Techs", "टेक्नीशियन")
    val catalog get() = t("Catalog", "कैटलॉग")
    val billingAndSettings get() = t("Controls", "नियंत्रण")
    val signOut get() = t("Sign Out", "साइन आउट")
    val bookNow get() = t("Book Service", "सेवा बुक करें")
    val trackLive get() = t("Live GPS Track", "लाइव GPS ट्रैक")
    val callTech get() = t("Call Tech", "कॉल करें")
    val callCustomer get() = t("Call Customer", "ग्राहक को कॉल")
    val chat get() = t("Chat", "चैट")
    val payBill get() = t("Pay Bill", "बिल भुगतान")
    val cancelBooking get() = t("Cancel", "रद्द करें")
    val rateService get() = t("Rate & Review", "रेटिंग दें")
    val goOnline get() = t("Online for Jobs", "काम के लिए ऑनलाइन")
    val offlineNow get() = t("Offline", "ऑफ़लाइन")
    val subscriptionExpiredLock get() = t(
        "Subscription required or expired. Renew a plan to accept jobs and go online.",
        "सदस्यता आवश्यक या समाप्त हो गई है। काम स्वीकार करने के लिए प्लान नवीनीकृत करें।"
    )
    val notifications get() = t("Notifications", "सूचनाएं")
    val offers get() = t("Offers", "ऑफ़र")
}
