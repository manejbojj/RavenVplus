package keystrokesmod.clickgui.components.impl;

import keystrokesmod.Raven;
import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.clickgui.ModuleDescriptions;
import keystrokesmod.clickgui.components.Component;
import keystrokesmod.module.Module;
import keystrokesmod.module.setting.Setting;
import keystrokesmod.module.setting.impl.BlockListSetting;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.ColorSetting;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.GroupSetting;
import keystrokesmod.module.setting.impl.InventoryItemListSetting;
import keystrokesmod.module.setting.impl.ItemListSetting;
import keystrokesmod.module.setting.impl.KeySetting;
import keystrokesmod.module.setting.impl.CpsPreviewSetting;
import keystrokesmod.module.setting.impl.PlayerListSetting;
import keystrokesmod.module.setting.impl.PotionListSetting;
import keystrokesmod.module.setting.impl.RangeSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.module.setting.impl.StringListSetting;
import keystrokesmod.module.setting.impl.TextSetting;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.Timer;
import keystrokesmod.utility.font.RavenFontRenderer;
import keystrokesmod.utility.profile.Manager;
import keystrokesmod.utility.profile.ProfileModule;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One module row. Collapsed rows are a single line of text inside a category
 * column; right-clicking expands the setting rows underneath the row.
 */
public class ModuleComponent extends Component {
    public static final float HEADER_HEIGHT = 11.0f;
    public static final float CARD_GAP = 0.0f;
    private static final float BOTTOM_PADDING = 5.0f;
    private static final float ROW_SPACING = 1.0f;
    private static final float GROUP_INDENT = 12.0f;

    public Module mod;
    public CategoryComponent categoryComponent;
    public float yPos;
    public ArrayList<Component> settings = new ArrayList<Component>();
    public boolean isOpened;

    private final boolean managerCard;
    private float contentHeight;
    private float progress;
    private float animationStart;
    private float animationTarget;
    private Timer expandTimer;

    private boolean hovering;
    private float hoverAmount;
    private Timer hoverTimer;

    private final Map<Component, GroupComponent> owningGroups = new IdentityHashMap<Component, GroupComponent>();
    private final Map<String, GroupComponent> groupsByName = new HashMap<String, GroupComponent>();

    public ModuleComponent(Module mod, CategoryComponent category, float yPos) {
        this.mod = mod;
        this.categoryComponent = category;
        this.yPos = yPos;
        this.managerCard = mod instanceof Manager || mod instanceof keystrokesmod.script.Manager;
        this.isOpened = false;
        this.progress = 0.0f;
        this.animationStart = 0.0f;
        this.animationTarget = 0.0f;
        rebuildSettingsList();
    }

    // ------------------------------------------------------------------- rows

    private void rebuildSettingsList() {
        this.settings = new ArrayList<Component>();
        if (this.mod == null) {
            return;
        }

        for (Setting setting : this.mod.getSettings()) {
            if (setting instanceof DescriptionSetting) {
                continue;
            }
            Component row = createRow(setting);
            if (row != null) {
                this.settings.add(row);
            }
        }
        if (!this.managerCard) {
            this.settings.add(new BindComponent(this, 0.0f));
        }
        rebuildGroupCache();
    }

    private Component createRow(Setting setting) {
        if (setting instanceof RangeSetting) {
            return new RangeSliderComponent((RangeSetting) setting, this, 0.0f);
        }
        if (setting instanceof CpsPreviewSetting) {
            return new CpsPreviewComponent((CpsPreviewSetting) setting, this, 0.0f);
        }
        if (setting instanceof SliderSetting) {
            return new SliderComponent((SliderSetting) setting, this, 0.0f);
        }
        if (setting instanceof ButtonSetting) {
            return new ButtonComponent(this.mod, (ButtonSetting) setting, this, 0.0f);
        }
        if (setting instanceof KeySetting) {
            return new BindComponent(this, (KeySetting) setting, 0.0f);
        }
        if (setting instanceof GroupSetting) {
            return new GroupComponent((GroupSetting) setting, this, 0.0f);
        }
        if (setting instanceof ColorSetting) {
            return new ColorComponent((ColorSetting) setting, this, 0.0f);
        }
        if (setting instanceof PotionListSetting) {
            return new PotionSearchComponent((PotionListSetting) setting, this, 0.0f);
        }
        if (setting instanceof InventoryItemListSetting) {
            return new InventoryItemSearchComponent((InventoryItemListSetting) setting, this, 0.0f);
        }
        if (setting instanceof ItemListSetting) {
            return new ItemSearchComponent((ItemListSetting) setting, this, 0.0f);
        }
        if (setting instanceof keystrokesmod.module.setting.impl.BlockListSetting) {
            return new BlockSearchComponent((BlockListSetting) setting, this, 0.0f);
        }
        if (setting instanceof PlayerListSetting) {
            return new PlayerListComponent((PlayerListSetting) setting, this, 0.0f);
        }
        if (setting instanceof StringListSetting) {
            return new StringListComponent((StringListSetting) setting, this, 0.0f);
        }
        if (setting instanceof TextSetting) {
            return new TextFieldComponent((TextSetting) setting, this, 0.0f);
        }
        return null;
    }

    private void rebuildGroupCache() {
        owningGroups.clear();
        groupsByName.clear();
        for (Component component : settings) {
            if (component instanceof GroupComponent) {
                groupsByName.put(((GroupComponent) component).setting.getName(), (GroupComponent) component);
            }
        }
        for (Component component : settings) {
            String name = groupNameFor(component);
            if (!name.isEmpty()) {
                GroupComponent group = groupsByName.get(name);
                if (group != null) {
                    owningGroups.put(component, group);
                }
            }
        }
    }

    private String groupNameFor(Component component) {
        if (component instanceof SliderComponent) {
            SliderSetting setting = ((SliderComponent) component).sliderSetting;
            return setting.groupSetting == null ? "" : setting.groupSetting.getName();
        }
        if (component instanceof ButtonComponent) {
            ButtonSetting setting = ((ButtonComponent) component).buttonSetting;
            return setting.group == null ? "" : setting.group.getName();
        }
        if (component instanceof BindComponent) {
            KeySetting setting = ((BindComponent) component).keySetting;
            return setting == null || setting.group == null ? "" : setting.group.getName();
        }
        if (component instanceof ColorComponent) {
            ColorSetting setting = ((ColorComponent) component).colorSetting;
            return setting.groupSetting == null ? "" : setting.groupSetting.getName();
        }
        if (component instanceof SettingRow) {
            return ((SettingRow) component).getGroupName();
        }
        return "";
    }

    // ---------------------------------------------------------------- layout

    @Override
    public void updateHeight(float newY) {
        // Advance the reveal animation before measuring so the cards below are
        // positioned with the same height this frame renders, not last frame's.
        updateAnimationState();
        this.yPos = newY;
        float cursor = newY + HEADER_HEIGHT + 5.0f;

        for (Component component : this.settings) {
            if (component instanceof SettingRow) {
                GroupComponent owner = owningGroups.get(component);
                ((SettingRow) component).setIndent(owner == null ? 0.0f : GROUP_INDENT);
            }
            component.updateHeight(cursor);

            if (!component.isBaseVisible()) {
                continue;
            }
            GroupComponent owner = owningGroups.get(component);
            if (owner != null && !owner.isOpened()) {
                continue;
            }
            cursor += component.getHeightF() + ROW_SPACING;
        }

        this.contentHeight = Math.max(0.0f,
                cursor - (newY + HEADER_HEIGHT) - ROW_SPACING + BOTTOM_PADDING);
    }

    @Override
    public float getHeightF() {
        return HEADER_HEIGHT + this.contentHeight * this.progress;
    }

    @Override
    public int getHeight() {
        return Math.round(getHeightF());
    }

    public void updateAnimationState() {
        if (this.expandTimer == null) {
            return;
        }
        long elapsed = System.currentTimeMillis() - this.expandTimer.last;
        if (elapsed >= 200L) {
            this.progress = this.animationTarget;
            this.animationStart = this.animationTarget;
            this.expandTimer = null;
        } else {
            this.progress = this.expandTimer.getValueFloat(this.animationStart, this.animationTarget, 2);
        }
    }

    public void updateHoverState() {
        if (this.hoverTimer == null) {
            return;
        }
        if (System.currentTimeMillis() - this.hoverTimer.last >= 120L) {
            this.hoverTimer = null;
            this.hoverAmount = this.hovering ? 1.0f : 0.0f;
        } else {
            this.hoverAmount = this.hoverTimer.getValueFloat(this.hovering ? 0.0f : 1.0f,
                    this.hovering ? 1.0f : 0.0f, 1);
        }
    }

    // --------------------------------------------------------------- rendering

    public void render() {
        updateAnimationState();
        updateHoverState();

        float cardX = categoryComponent.getX();
        float cardWidth = categoryComponent.getWidth();
        float cardTop = categoryComponent.getModuleY() + yPos;
        float cardBottom = cardTop + getHeightF();

        if (cardBottom < categoryComponent.getViewportTop() - 2.0f
                || cardTop > categoryComponent.getViewportBottom() + 2.0f) {
            return;
        }

        if (this.hoverAmount > 0.02f || this.isOpened) {
            int fill = this.hoverAmount > 0.02f
                    ? ClickGuiTheme.mix(ClickGuiTheme.PANEL, ClickGuiTheme.CARD_HOVER, this.hoverAmount)
                    : ClickGuiTheme.CARD_EXPANDED;
            RenderUtils.drawRect(cardX, cardTop, cardX + cardWidth, cardTop + HEADER_HEIGHT, fill);
        }

        if (this.isOpened) {
            RenderUtils.drawRect(cardX, cardTop, cardX + 2.0f, cardTop + HEADER_HEIGHT, ClickGuiTheme.ACCENT);
        }

        RavenFontRenderer titleRenderer = ClickGuiTheme.columnFont(cardWidth);
        int titleColor = ClickGuiTheme.TEXT;
        if (this.mod != null && (this.mod.isEnabled() || this.mod instanceof keystrokesmod.module.impl.client.Gui)) {
            titleColor = ClickGuiTheme.ACCENT;
        }
        if (this.mod != null && this.mod.script != null && this.mod.script.error) {
            titleColor = ClickGuiTheme.DANGER;
        }
        if (this.mod instanceof ProfileModule && !((ProfileModule) this.mod).saved) {
            titleColor = ClickGuiTheme.ACCENT;
        }

        String name = this.mod == null ? "Module" : this.mod.getName();
        ClickGuiTheme.drawTrimmed(titleRenderer, name, cardX + 7.0f,
                ClickGuiTheme.textY(cardTop, HEADER_HEIGHT, titleRenderer), titleColor,
                cardWidth - 16.0f);

        if (this.hoverAmount > 0.02f || this.isOpened) {
            int dotColor = this.isOpened
                    ? ClickGuiTheme.ACCENT : ClickGuiTheme.withAlpha(ClickGuiTheme.TEXT, 80);
            float dotX = cardX + cardWidth - 9.0f;
            float dotY = cardTop + HEADER_HEIGHT / 2.0f - 1.0f;
            for (int i = 0; i < 3; i++) {
                RenderUtils.drawRect(dotX + i * 3.0f, dotY, dotX + i * 3.0f + 1.2f, dotY + 1.2f, dotColor);
            }
        }

        float revealHeight = this.contentHeight * this.progress;
        if (revealHeight > 0.0f) {
            float revealTop = cardTop + HEADER_HEIGHT;
            RenderUtils.drawRect(cardX + 7.0f, revealTop, cardX + cardWidth - 7.0f, revealTop + 0.5f,
                    ClickGuiTheme.DIVIDER);

            RenderUtils.scissorPushGui(cardX, revealTop, cardWidth, revealHeight);
            for (Component component : this.settings) {
                if (isVisible(component)) {
                    component.render();
                }
            }
            RenderUtils.scissorPop();
        }
    }

    public void drawScreen(int mouseX, int mouseY) {
        float cardX = categoryComponent.getX();
        float cardWidth = categoryComponent.getWidth();
        float cardTop = categoryComponent.getModuleY() + yPos;
        float cardBottom = cardTop + getHeightF();

        boolean overHeader = overHeader(mouseX, mouseY);

        if (overHeader != this.hovering) {
            this.hovering = overHeader;
            this.hoverTimer = new Timer(130.0f);
            this.hoverTimer.start();
        }

        if (this.isOpened) {
            for (Component component : this.settings) {
                if (isVisible(component)) {
                    component.drawScreen(mouseX, mouseY);
                }
            }
        }
    }

    public boolean overHeader(int mouseX, int mouseY) {
        float cardX = categoryComponent.getX();
        float cardTop = categoryComponent.getModuleY() + yPos;
        return mouseX >= cardX && mouseX <= cardX + categoryComponent.getWidth()
                && mouseY >= cardTop && mouseY <= cardTop + HEADER_HEIGHT
                && mouseY >= categoryComponent.getViewportTop()
                && mouseY <= categoryComponent.getViewportBottom();
    }

    public boolean onClick(int mouseX, int mouseY, int button) {
        if (mouseY < categoryComponent.getViewportTop() || mouseY > categoryComponent.getViewportBottom()) {
            return false;
        }

        float cardX = categoryComponent.getX();
        float cardWidth = categoryComponent.getWidth();
        float cardTop = categoryComponent.getModuleY() + yPos;

        boolean overHeader = mouseX >= cardX && mouseX <= cardX + cardWidth
                && mouseY >= cardTop && mouseY <= cardTop + HEADER_HEIGHT;

        if (overHeader) {
            if (button == 0 && this.mod != null && this.mod.canBeEnabled()) {
                this.mod.toggle();
                if (this.mod.moduleCategory() != Module.category.profiles && Raven.currentProfile != null) {
                    Raven.currentProfile.getModule().saved = false;
                }
                return true;
            }
            if (button == 1) {
                toggleOpen();
                return true;
            }
            return true;
        }

        if (this.isOpened && this.progress > 0.85f) {
            for (Component component : this.settings) {
                if (isVisible(component) && component.onClick(mouseX, mouseY, button)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void toggleOpen() {
        this.isOpened = !this.isOpened;
        this.animationStart = this.progress;
        this.animationTarget = this.isOpened ? 1.0f : 0.0f;
        this.expandTimer = new Timer(200.0f);
        this.expandTimer.start();
    }

    public void closeSettings() {
        this.isOpened = false;
        this.progress = 0.0f;
        this.animationStart = 0.0f;
        this.animationTarget = 0.0f;
        this.expandTimer = null;
    }

    public void mouseReleased(int mouseX, int mouseY, int button) {
        for (Component component : this.settings) {
            component.mouseReleased(mouseX, mouseY, button);
        }
    }

    public void keyTyped(char typedChar, int keyCode) {
        for (Component component : this.settings) {
            component.keyTyped(typedChar, keyCode);
        }
    }

    public void onScroll(int scroll) {
        for (Component component : this.settings) {
            component.onScroll(scroll);
        }
    }

    public void onGuiClosed() {
        this.expandTimer = null;
        this.progress = this.isOpened ? 1.0f : 0.0f;
        this.animationStart = this.progress;
        this.animationTarget = this.progress;
        this.hoverTimer = null;
        this.hovering = false;
        this.hoverAmount = 0.0f;
        for (Component component : this.settings) {
            component.onGuiClosed();
        }
        if (this.mod != null) {
            this.mod.onSettingsGuiClosed();
        }
    }

    // ----------------------------------------------------------------- helpers

    public void reloadSettings() {
        boolean opened = this.isOpened;
        rebuildSettingsList();
        this.isOpened = opened;
        this.progress = this.isOpened ? 1.0f : 0.0f;
        this.animationStart = this.progress;
        this.animationTarget = this.progress;
        this.expandTimer = null;
        categoryComponent.updateHeight();
    }

    public void restoreOpenState(boolean opened) {
        this.isOpened = opened;
        this.progress = this.isOpened ? 1.0f : 0.0f;
        this.animationStart = this.progress;
        this.animationTarget = this.progress;
        this.expandTimer = null;
    }

    public void updateSettingPositions() {
        categoryComponent.updateHeight();
    }

    public void onSliderChange() {
        for (Component component : this.settings) {
            if (component instanceof SliderComponent) {
                ((SliderComponent) component).onSliderChange();
            }
        }
    }

    public boolean settingsInteractive() {
        return this.progress > 0.85f;
    }

    public boolean isVisible(Component component) {
        if (!component.isBaseVisible()) {
            return false;
        }
        GroupComponent owner = owningGroups.get(component);
        return owner == null || owner.isOpened();
    }

    public boolean matchesFilter(String filter) {
        if (filter == null || filter.isEmpty() || this.mod == null) {
            return true;
        }
        String searchable = (this.mod.getName() + " " + this.mod.moduleCategory().name() + " " + getDescription())
                .toLowerCase(Locale.ROOT);
        for (String term : filter.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (!term.isEmpty() && !searchable.contains(term)) {
                return false;
            }
        }
        return true;
    }

    public String getDescription() {
        if (this.mod == null) {
            return "";
        }
        String description = ModuleDescriptions.get(this.mod.getName());
        if (description != null && !description.isEmpty()) {
            return description;
        }
        for (Setting setting : this.mod.getSettings()) {
            if (setting instanceof DescriptionSetting) {
                String value = ((DescriptionSetting) setting).getDesc();
                if (value != null && !value.isEmpty()) {
                    return value;
                }
            }
        }
        if (this.mod instanceof ProfileModule) {
            return "Loads this configuration profile.";
        }
        if (this.mod instanceof Manager) {
            return "Create and manage your configuration profiles.";
        }
        if (this.mod instanceof keystrokesmod.script.Manager) {
            return "Load and manage Java script modules.";
        }
        if (this.mod.script != null) {
            return "Scripted module.";
        }
        return "";
    }

    public boolean isOpened() {
        return this.isOpened;
    }

    public boolean isExpandingSettings() {
        return this.expandTimer != null && this.animationTarget > this.progress;
    }

    public float getContentHeight() {
        return this.contentHeight;
    }

    public boolean isManagerCard() {
        return managerCard;
    }

    public List<Component> getSettings() {
        return this.settings;
    }
}
