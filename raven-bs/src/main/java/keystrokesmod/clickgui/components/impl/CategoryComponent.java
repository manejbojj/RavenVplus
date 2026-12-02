package keystrokesmod.clickgui.components.impl;

import keystrokesmod.Raven;
import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.clickgui.animation.ScrollOffsetAnimation;
import keystrokesmod.clickgui.components.Component;
import keystrokesmod.module.Module;
import keystrokesmod.module.impl.client.Gui;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.profile.Manager;
import keystrokesmod.utility.font.RavenFontRenderer;
import keystrokesmod.utility.profile.Profile;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * One category column in the click GUI: a maroon header followed by compact
 * module rows. Columns are positioned by ClickGui; this class owns the module
 * list, header, and the column's own vertical scrolling.
 */
public class CategoryComponent {
    public static final float HEADER_HEIGHT = 16.0f;

    public List<ModuleComponent> modules = new CopyOnWriteArrayList<ModuleComponent>();
    public Module.category category;
    private final List<Module.category> moduleCategories = new ArrayList<Module.category>();
    public boolean opened;
    public float x;
    public float y;
    public float width;
    public float moduleY;

    private String displayName;
    private String searchFilter = "";

    private float viewportHeight;
    private float contentHeight;
    private float maxScroll;
    private float scroll;
    private final ScrollOffsetAnimation scrollAnim = new ScrollOffsetAnimation(170);

    private float screenWidth;
    private float screenHeight;

    private boolean draggingScrollbar;
    private float scrollbarGrabOffset;
    private ModuleComponent autoScrollModule;
    private float autoScrollHeight = -1.0f;

    public long lastInteractedTime = 0L;

    public CategoryComponent(Module.category category) {
        this(category.name(), category);
    }

    public CategoryComponent(String displayName, Module.category... categories) {
        if (categories == null || categories.length == 0) {
            throw new IllegalArgumentException("At least one module category is required");
        }
        this.category = categories[0];
        for (Module.category moduleCategory : categories) {
            this.moduleCategories.add(moduleCategory);
        }
        this.displayName = displayName == null ? categories[0].name() : displayName;
        this.width = 200.0f;
        this.x = 0.0f;
        this.y = 0.0f;
        this.moduleY = 0.0f;
        this.buildModules(null);
    }

    // ------------------------------------------------------------------- layout

    public void setViewport(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = Math.max(1.0f, width);
        this.viewportHeight = Math.max(1.0f, height);
    }

    public float getViewportTop() {
        return this.y;
    }

    public float getViewportBottom() {
        return this.y + this.viewportHeight;
    }

    public float getViewportHeight() {
        return this.viewportHeight;
    }

    public boolean overViewport(int mouseX, int mouseY) {
        return mouseX >= this.x - 2 && mouseX <= this.x + this.width + 4
                && mouseY >= this.y - 2 && mouseY <= this.y + this.viewportHeight + 2;
    }

    public boolean overHeader(int mouseX, int mouseY) {
        return mouseX >= this.x && mouseX <= this.x + this.width
                && mouseY >= this.y - HEADER_HEIGHT && mouseY <= this.y;
    }

    public boolean canScroll() {
        return this.maxScroll > 0.5f;
    }

    public boolean hasOpenModule() {
        for (ModuleComponent module : getVisibleModules()) {
            if (module.isOpened()) {
                return true;
            }
        }
        return false;
    }

    public boolean overModuleHeader(int mouseX, int mouseY) {
        return moduleAtHeader(mouseX, mouseY) != null;
    }

    public ModuleComponent moduleAtHeader(int mouseX, int mouseY) {
        for (ModuleComponent module : getVisibleModules()) {
            if (module.overHeader(mouseX, mouseY)) {
                return module;
            }
        }
        return null;
    }

    public void focusModule(ModuleComponent module) {
        this.autoScrollModule = module;
        this.autoScrollHeight = -1.0f;
    }

    public void focusOpenModule() {
        for (ModuleComponent module : getVisibleModules()) {
            if (module.isOpened()) {
                focusModule(module);
                return;
            }
        }
    }

    private void layoutModules() {
        float cursor = 0.0f;
        for (ModuleComponent module : getVisibleModules()) {
            module.updateHeight(cursor);
            cursor += module.getHeightF() + ModuleComponent.CARD_GAP;
        }
        this.contentHeight = Math.max(0.0f, cursor - ModuleComponent.CARD_GAP);
        this.maxScroll = Math.max(0.0f, this.contentHeight - Math.max(1.0f, this.viewportHeight));
        this.scrollAnim.clampTarget(0.0f, this.maxScroll);
        this.scroll = Math.max(0.0f, Math.min(this.maxScroll, this.scrollAnim.getValue()));
        if (this.autoScrollModule != null) {
            if (!this.autoScrollModule.isOpened() || !this.modules.contains(this.autoScrollModule)) {
                this.autoScrollModule = null;
            } else {
                float height = this.autoScrollModule.getHeightF();
                boolean expanding = this.autoScrollModule.isExpandingSettings();
                if (expanding || this.autoScrollHeight < 0.0f) {
                    if (height != this.autoScrollHeight) {
                        this.autoScrollHeight = height;
                        this.scroll = Math.max(0.0f,
                                Math.min(this.maxScroll, this.autoScrollModule.yPos - 2.0f));
                        this.scrollAnim.reset(this.scroll);
                    }
                    if (!expanding) {
                        this.autoScrollModule = null;
                    }
                } else {
                    // Once the panel has settled, controls that change their own
                    // height must not pull the column out from under the cursor.
                    this.autoScrollModule = null;
                }
            }
        }
        this.moduleY = this.y - this.scroll;
    }

    // ----------------------------------------------------------------- rendering

    public void renderColumn(int mouseX, int mouseY) {
        layoutModules();
        float headerTop = this.y - HEADER_HEIGHT;
        float bodyHeight = this.contentHeight <= 0.0f
                ? 24.0f
                : Math.min(this.viewportHeight, this.contentHeight + 4.0f);
        bodyHeight = Math.max(1.0f, bodyHeight);

        RenderUtils.drawRect(this.x, this.y, this.x + this.width, this.y + bodyHeight, ClickGuiTheme.PANEL);
        RenderUtils.drawRect(this.x, headerTop, this.x + this.width, this.y, ClickGuiTheme.HEADER);
        RenderUtils.drawRect(this.x, this.y - 1.0f, this.x + this.width, this.y, ClickGuiTheme.HEADER_BORDER);

        RavenFontRenderer headerRenderer = ClickGuiTheme.columnFont(this.width);
        String count = "[" + getVisibleModules().size() + "]";
        float countWidth = headerRenderer.getStringWidth(count);
        float textY = ClickGuiTheme.textY(headerTop, HEADER_HEIGHT, headerRenderer) + 1.0f;
        ClickGuiTheme.drawTrimmed(headerRenderer, this.displayName, this.x + 6.0f, textY,
                ClickGuiTheme.HEADER_TEXT, this.width - countWidth - 16.0f);
        headerRenderer.drawString(count, this.x + this.width - 7.0f - countWidth, textY,
                ClickGuiTheme.HEADER_COUNT, false);

        RenderUtils.scissorPushGui(this.x, this.y, this.width, bodyHeight);
        for (ModuleComponent module : getVisibleModules()) {
            module.render();
        }
        RenderUtils.scissorPop();

        for (ModuleComponent module : getVisibleModules()) {
            module.drawScreen(mouseX, mouseY);
        }
        drawScrollbar();
    }

    public void render(FontRenderer renderer) {
        layoutModules();
        for (ModuleComponent module : getVisibleModules()) {
            module.render();
        }
    }

    public void drawScreen(int mouseX, int mouseY) {
        for (ModuleComponent module : getVisibleModules()) {
            module.drawScreen(mouseX, mouseY);
        }
    }

    public void drawScrollbar() {
        if (this.maxScroll <= 0.5f) {
            return;
        }
        float barX = getScrollbarX();
        float barTop = this.y;
        float barHeight = this.viewportHeight;
        ClickGuiTheme.roundedRect(barX, barTop, 2.0f, barHeight, 1.0f,
                ClickGuiTheme.withAlpha(ClickGuiTheme.TEXT, 24));

        float thumbHeight = getScrollbarThumbHeight();
        float thumbTop = getScrollbarThumbTop(thumbHeight);
        int thumbColor = this.draggingScrollbar
                ? ClickGuiTheme.ACCENT : ClickGuiTheme.withAlpha(ClickGuiTheme.TEXT, 102);
        ClickGuiTheme.roundedRect(barX, thumbTop, 2.0f, thumbHeight, 1.0f, thumbColor);
    }

    private float getScrollbarThumbHeight() {
        float ratio = Math.max(0.0f, Math.min(1.0f, this.viewportHeight / Math.max(1.0f, this.contentHeight)));
        return Math.max(20.0f, this.viewportHeight * ratio);
    }

    private float getScrollbarThumbTop(float thumbHeight) {
        float travel = Math.max(0.0f, this.viewportHeight - thumbHeight);
        float ratio = this.maxScroll <= 0.0f ? 0.0f : this.scroll / this.maxScroll;
        return this.y + travel * ratio;
    }

    private float getScrollbarX() {
        return this.x + this.width - 3.0f;
    }

    private boolean isOverScrollbar(int mouseX, int mouseY) {
        if (this.maxScroll <= 0.5f) {
            return false;
        }
        return mouseX >= getScrollbarX() - 3 && mouseX <= getScrollbarX() + 4
                && mouseY >= this.y && mouseY <= this.y + this.viewportHeight;
    }

    // --------------------------------------------------------------------- input

    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) {
            for (ModuleComponent module : getVisibleModules()) {
                if (module.onClick(mouseX, mouseY, button)) {
                    return true;
                }
            }
            return false;
        }

        if (isOverScrollbar(mouseX, mouseY)) {
            float thumbHeight = getScrollbarThumbHeight();
            float thumbTop = getScrollbarThumbTop(thumbHeight);
            if (mouseY >= thumbTop && mouseY <= thumbTop + thumbHeight) {
                this.draggingScrollbar = true;
                this.scrollbarGrabOffset = mouseY - thumbTop;
            } else {
                float travel = Math.max(1.0f, this.viewportHeight - thumbHeight);
                float ratio = Math.max(0.0f, Math.min(1.0f, (mouseY - this.y - thumbHeight / 2.0f) / travel));
                this.scroll = ratio * this.maxScroll;
                this.scrollAnim.reset(this.scroll);
            }
            return true;
        }

        for (ModuleComponent module : getVisibleModules()) {
            if (module.onClick(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    public void mouseClickMove(int mouseX, int mouseY, int button) {
        if (this.draggingScrollbar) {
            float thumbHeight = getScrollbarThumbHeight();
            float travel = Math.max(1.0f, this.viewportHeight - thumbHeight);
            float top = Math.max(this.y, Math.min(this.y + travel, mouseY - this.scrollbarGrabOffset));
            float ratio = (top - this.y) / travel;
            this.scroll = ratio * this.maxScroll;
            this.scrollAnim.reset(this.scroll);
        }
    }

    public void mouseReleased(int mouseX, int mouseY, int button) {
        this.draggingScrollbar = false;
        for (ModuleComponent module : getVisibleModules()) {
            module.mouseReleased(mouseX, mouseY, button);
        }
    }

    public boolean onScroll(int mouseScrollInput, float mouseX, float mouseY) {
        if (!overViewport((int) mouseX, (int) mouseY)) {
            return false;
        }

        // An active keybind row captures the wheel as the new bind.
        boolean captured = false;
        for (ModuleComponent module : getVisibleModules()) {
            if (!module.isOpened()) {
                continue;
            }
            for (Component component : module.settings) {
                if (component instanceof BindComponent && module.isVisible(component)
                        && ((BindComponent) component).isBinding) {
                    component.onScroll(mouseScrollInput);
                    captured = true;
                }
            }
        }
        if (captured) {
            return true;
        }

        // Nested dropdown / selected-entry lists get the wheel next.
        for (ModuleComponent module : getVisibleModules()) {
            if (!module.isOpened()) {
                continue;
            }
            for (Component component : module.settings) {
                if (!module.isVisible(component)) {
                    continue;
                }
                if (component instanceof AbstractSearchListComponent
                        && ((AbstractSearchListComponent) component).capturesCategoryScroll(mouseX, mouseY)) {
                    component.onScroll(mouseScrollInput);
                    return true;
                }
                if (component instanceof PlayerListComponent
                        && ((PlayerListComponent) component).capturesCategoryScroll(mouseX, mouseY)) {
                    component.onScroll(mouseScrollInput);
                    return true;
                }
                if (component instanceof StringListComponent
                        && ((StringListComponent) component).capturesCategoryScroll(mouseX, mouseY)) {
                    component.onScroll(mouseScrollInput);
                    return true;
                }
            }
        }

        if (this.maxScroll <= 0.5f) {
            return false;
        }
        float speed = Gui.scrollSpeed == null ? 20.0f : (float) Gui.scrollSpeed.getInput();
        float delta = speed * (mouseScrollInput / 120.0f);
        this.scrollAnim.setTarget(this.scrollAnim.getTarget() - delta);
        this.scrollAnim.clampTarget(0.0f, this.maxScroll);
        this.markInteracted();
        return true;
    }

    // ------------------------------------------------------------------ modules

    public List<ModuleComponent> getModules() {
        return this.modules;
    }

    public List<ModuleComponent> getVisibleModules() {
        if (this.searchFilter.isEmpty()) {
            return this.modules;
        }
        List<ModuleComponent> visible = new ArrayList<ModuleComponent>();
        for (ModuleComponent module : this.modules) {
            if (module.matchesFilter(this.searchFilter)) {
                visible.add(module);
            }
        }
        return visible;
    }

    public void setSearchFilter(String searchFilter) {
        this.searchFilter = searchFilter == null ? "" : searchFilter.trim().toLowerCase(Locale.ROOT);
    }

    public void setSearchModules(List<ModuleComponent> searchModules) {
        this.modules.clear();
        for (ModuleComponent module : searchModules) {
            module.categoryComponent = this;
            this.modules.add(module);
        }
        this.searchFilter = "";
        this.scroll = 0.0f;
        this.scrollAnim.reset(0.0f);
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName == null ? prettyName(category.name()) : displayName;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public void reloadModules() {
        Map<String, Boolean> openStates = captureModuleOpenStates();
        this.buildModules(openStates);
        resetScroll();
        notifyModulesReloaded();
    }

    public void reloadModules(boolean isProfile) {
        Map<String, Boolean> openStates = captureModuleOpenStates();
        this.modules.clear();

        if ((this.category == Module.category.profiles && isProfile)
                || (this.category == Module.category.scripts && !isProfile)) {
            ModuleComponent manager = new ModuleComponent(isProfile ? new Manager() : new keystrokesmod.script.Manager(), this, 0.0f);
            manager.restoreOpenState(false);
            this.modules.add(manager);

            if ((Raven.profileManager == null && isProfile) || (Raven.scriptManager == null && !isProfile)) {
                resetScroll();
                notifyModulesReloaded();
                return;
            }

            if (isProfile) {
                for (Profile profile : Raven.profileManager.profiles) {
                    ModuleComponent component = new ModuleComponent(profile.getModule(), this, 0.0f);
                    component.restoreOpenState(Boolean.TRUE.equals(openStates.get(profile.getModule().getName())));
                    this.modules.add(component);
                }
            } else {
                Collection<Module> modulesCollection = Raven.scriptManager.scripts.values();
                List<Module> sortedModules = modulesCollection.stream()
                        .sorted(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER))
                        .collect(Collectors.toList());
                for (Module module : sortedModules) {
                    ModuleComponent component = new ModuleComponent(module, this, 0.0f);
                    component.restoreOpenState(Boolean.TRUE.equals(openStates.get(module.getName())));
                    this.modules.add(component);
                }
            }
        }

        resetScroll();
        notifyModulesReloaded();
    }

    private void notifyModulesReloaded() {
        if (Raven.clickGui != null) {
            Raven.clickGui.onCategoryModulesReloaded(this);
        }
    }

    private void buildModules(Map<String, Boolean> openStates) {
        this.modules.clear();
        if (Raven.getModuleManager() == null) {
            return;
        }
        List<Module> categoryModules = new ArrayList<Module>();
        for (Module.category moduleCategory : this.moduleCategories) {
            categoryModules.addAll(Raven.getModuleManager().inCategory(moduleCategory));
        }
        categoryModules.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        for (Module module : categoryModules) {
            ModuleComponent component = new ModuleComponent(module, this, 0.0f);
            if (openStates != null) {
                component.restoreOpenState(Boolean.TRUE.equals(openStates.get(module.getName())));
            }
            this.modules.add(component);
        }
    }

    private Map<String, Boolean> captureModuleOpenStates() {
        Map<String, Boolean> openStates = new HashMap<String, Boolean>();
        for (ModuleComponent component : this.modules) {
            if (component.mod != null) {
                openStates.put(component.mod.getName(), component.isOpened);
            }
        }
        return openStates;
    }

    private void resetScroll() {
        this.scroll = 0.0f;
        this.scrollAnim.reset(0.0f);
    }

    // -------------------------------------------------------------------- legacy

    public boolean isOpened() {
        return this.opened;
    }

    public void onGuiClosed() {
        this.draggingScrollbar = false;
        this.scroll = this.scrollAnim.getTarget();
        this.scrollAnim.reset(this.scroll);
    }

    public void markInteracted() {
        this.lastInteractedTime = System.currentTimeMillis();
    }

    public float getX() {
        return this.x;
    }

    public float getY() {
        return this.y;
    }

    public float getModuleY() {
        return this.moduleY;
    }

    public float getWidth() {
        return this.width;
    }

    public void setX(float newX, boolean limit) {
        this.x = newX;
    }

    public void setY(float newY, boolean limit) {
        this.y = newY;
    }

    public void setScreenSize(float screenWidth, float screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    public void limitPositions() {
        // Layout is fixed; retained for profile compatibility.
    }

    public void applySavedState(float x, float y, boolean opened, boolean clampToScreen) {
        this.opened = opened;
    }

    public void updateHeight() {
        // Heights are recomputed every frame in layoutModules().
    }

    public void mousePosition(int mouseX, int mouseY, boolean isTopmostUnderCursor) {
        // No free-position dragging any more.
    }

    public boolean overCategory(int mouseX, int mouseY) {
        return mouseX >= this.x && mouseX <= this.x + this.width
                && mouseY >= this.y && mouseY <= this.y + this.viewportHeight;
    }

    public boolean overRect(int mouseX, int mouseY) {
        return overCategory(mouseX, mouseY);
    }

    public boolean overTitle(int mouseX, int mouseY) {
        return false;
    }

    public boolean draggable(int mouseX, int mouseY) {
        return false;
    }

    private static String prettyName(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    public float getContentHeight() {
        return this.contentHeight;
    }

    public float getScreenWidth() {
        return this.screenWidth;
    }

    public float getScreenHeight() {
        return this.screenHeight;
    }
}
