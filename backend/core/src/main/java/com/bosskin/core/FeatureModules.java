package com.bosskin.core;

import java.util.Comparator;
import java.util.List;
import java.util.ServiceLoader;

/** Nạp mọi {@link FeatureModule} có trên classpath (một lần), theo {@link FeatureModule#order()}. */
final class FeatureModules {

    private static final List<FeatureModule> ALL = load();

    private FeatureModules() {}

    private static List<FeatureModule> load() {
        ClassLoader cl = FeatureModules.class.getClassLoader();
        return ServiceLoader.load(FeatureModule.class, cl).stream().map(ServiceLoader.Provider::get)
            .sorted(Comparator.comparingInt(FeatureModule::order)).toList();
    }

    static List<FeatureModule> all() { return ALL; }
}
