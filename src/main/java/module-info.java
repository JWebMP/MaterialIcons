module com.jwebmp.plugins.materialicons {
    exports com.jwebmp.plugins.materialicons;

    requires com.jwebmp.core;
    requires com.jwebmp.core.base.angular.client;
    requires com.guicedee.guicedinjection;

    provides com.jwebmp.core.services.IPageConfigurator with
            com.jwebmp.plugins.materialicons.MaterialIconsPageConfigurator;
    provides com.guicedee.client.services.config.IGuiceScanModuleExclusions with
            com.jwebmp.plugins.materialicons.implementations.MaterialIconsExclusionsModule;

    opens com.jwebmp.plugins.materialicons to
            tools.jackson.databind,
            com.jwebmp.core;

    provides com.guicedee.client.services.config.IGuiceScanJarExclusions with
            com.jwebmp.plugins.materialicons.implementations.MaterialIconsExclusionsModule;
}
