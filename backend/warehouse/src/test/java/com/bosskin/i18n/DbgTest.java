package com.bosskin.i18n;
import org.junit.jupiter.api.Test;
class DbgTest {
    @Test void dbg() throws Exception {
        System.out.println("BUNDLES=" + com.bosskin.core.CompanyFeatures.messageBundles());
        for (String loc : new String[]{"vi","vi_VN","en"}) {
            try { java.util.ResourceBundle b = java.util.ResourceBundle.getBundle("messages-warehouse", new java.util.Locale(loc.split("_")[0], loc.contains("_") ? "VN" : "")); System.out.println("RB " + loc + " -> " + b.getLocale() + " " + b.containsKey("warehouse.print.no")); }
            catch (Exception e) { System.out.println("RB " + loc + " FAIL " + e); }
        }
        System.out.println("URL=" + getClass().getClassLoader().getResource("messages-warehouse_vi.properties"));
        System.out.println("LOCALE_VI=" + com.bosskin.config.LocaleConfig.VI);
    }
}
