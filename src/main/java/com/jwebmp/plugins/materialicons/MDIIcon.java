package com.jwebmp.plugins.materialicons;

import com.jwebmp.core.base.html.Italic;
import com.jwebmp.core.base.interfaces.ICssClassName;
import com.jwebmp.core.base.interfaces.IComponentHierarchyBase;
import com.jwebmp.core.base.interfaces.IIcon;

/**
 * A material design icon using an older version - classes only web fonts. prefixed with mdi-
 */
public class MDIIcon<J extends MDIIcon<J>> extends Italic<J>
        implements IIcon<com.jwebmp.core.base.interfaces.IComponentHierarchyBase<?, ?>, J> {
    private ICssClassName icon;

    /**
     * An icon without a selection. No icon class is rendered until one is assigned with {@link #setIcon(ICssClassName)}.
     */
    public MDIIcon() {
        this(null);
    }

    /**
     * Creates an icon.
     *
     * @param icon the icon to display, a constant of {@link MDIIcons} or one of the {@code MDIIconsExtended} enums;
     *             when null no icon class is rendered
     */
    public MDIIcon(ICssClassName icon) {
        this.icon = icon;
    }

    @Override
    public void preConfigure() {
        if (!isConfigured() && icon != null) {
            addClass(icon);
        }
        super.preConfigure();
    }

    /**
     * The icon currently assigned to this component.
     *
     * @return the icon, or null when none is assigned
     */
    public ICssClassName getIcon() {
        return icon;
    }

    /**
     * Sets the icon to display.
     *
     * @param icon the icon
     * @return this component, for fluent calls
     */
    @SuppressWarnings("unchecked")
    public J setIcon(ICssClassName icon) {
        this.icon = icon;
        return (J) this;
    }

    @Override
    public String getClassName() {
        return icon == null ? null : icon.toString();
    }

    @Override
    public IComponentHierarchyBase<?, ?> getIconComponent() {
        return this;
    }
}
