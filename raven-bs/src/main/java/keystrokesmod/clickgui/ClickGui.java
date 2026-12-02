package keystrokesmod.clickgui;

import keystrokesmod.clickgui.components.FocusableTextComponent;
import keystrokesmod.clickgui.components.impl.BindComponent;
import keystrokesmod.clickgui.components.impl.CategoryComponent;
import keystrokesmod.clickgui.components.impl.ClickGuiTextField;
import keystrokesmod.clickgui.components.impl.ModuleComponent;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.impl.client.CommandLine;
import keystrokesmod.module.impl.client.Gui;
import keystrokesmod.module.impl.client.Settings;
import keystrokesmod.utility.CommandHandler;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.Timer;
import keystrokesmod.utility.font.RavenFontRenderer;
import keystrokesmod.utility.shader.BlurUtils;
import keystrokesmod.utility.shader.RoundedUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * RavenV+ click GUI.
 *
 * The interface is a horizontal strip of category columns. Every column has a
 * maroon header with the category name and module count, followed by compact
 * module rows. Left click toggles a module, right click opens its settings
 * inline. Columns that do not fit on screen can be reached with the mouse wheel
 * or the strip scrollbar at the bottom.
 */
public class ClickGui extends GuiScreen {
    private static final float STRIP_MARGIN = 8.0f;
    private static final float COLUMN_TOP = 8.0f;
    private static final float COLUMN_GAP = 3.0f;
    private static final float BOTTOM_MARGIN = 14.0f;
    private static final float SEARCH_TOP = 30.0f;
    private static final float SEARCH_FIELD_HEIGHT = 18.0f;
    /** Pre-scaled 64x58 copy of the 512x463 logo; small enough to mask quickly, large enough to filter smoothly. */
    private static final String BRAND_LOGO_PATH = "/assets/keystrokesmod/textures/gui/ravenv_logo_small.png";
    private static final float BRAND_TOP = 5.0f;
    private static final float BRAND_HEIGHT = 26.0f;
    private static final float BRAND_LOGO_HEIGHT = 24.0f;
    private static final float BRAND_LOGO_WIDTH = BRAND_LOGO_HEIGHT * 64.0f / 58.0f;
    private static final float BRANDED_COLUMN_TOP = BRAND_TOP + BRAND_HEIGHT + 6.0f;

    public static ArrayList<CategoryComponent> categories = new ArrayList<CategoryComponent>();

    private final Map<Module, ModuleComponent> searchResultComponents = new IdentityHashMap<Module, ModuleComponent>();
    private CategoryComponent searchResultsCategory;
    private boolean searchMode;

    private ClickGuiTextField searchInput;
    private String searchQuery = "";

    private Timer backgroundFade;
    private Timer blurSmooth;
    private ScaledResolution sr;
    private GuiTextField commandLineInput;
    private GuiButtonExt commandLineSend;

    private int actualScreenWidth;
    private int actualScreenHeight;
    private boolean pendingScaleRefresh;

    private float compactColumnWidth;
    private float expandedColumnWidth;
    private float columnHeight;
    private CategoryComponent focusCategory;
    private boolean focusOpenCategoryOnLayout;
    private float stripOffset;
    private float stripWidth;
    private float stripMaxOffset;
    private boolean draggingStrip;
    private float stripGrabOffset;

    private float stripBarX;
    private float stripBarY;
    private float stripBarWidth;
    private float stripBarHeight;
    private float stripThumbWidth;

    private float searchFieldX;
    private float searchFieldY;
    private float searchFieldWidth;
    private boolean initializingGui;

    public ClickGui() {
        categories = new ArrayList<CategoryComponent>();
        categories.add(createCategory("Combat", Module.category.combat));
        categories.add(createCategory("Movement", Module.category.movement));
        categories.add(createCategory("Player", Module.category.player));
        categories.add(createCategory("Render", Module.category.render));
        categories.add(createCategory("World", Module.category.world));
        categories.add(createCategory("Minigames", Module.category.minigames));
        categories.add(createCategory("Other", Module.category.fun, Module.category.other));
        categories.add(createCategory("Client", Module.category.client));
        categories.add(createCategory("Profiles", Module.category.profiles));
        categories.add(createCategory("Scripts", Module.category.scripts));
        searchResultsCategory = new CategoryComponent(Module.category.client);
        searchResultsCategory.setDisplayName("Search");
        searchResultsCategory.getModules().clear();
        initMain();
    }

    private static CategoryComponent createCategory(String name, Module.category... categories) {
        CategoryComponent component = new CategoryComponent(name, categories);
        component.setDisplayName(name);
        return component;
    }

    public void initMain() {
        (this.blurSmooth = this.backgroundFade = new Timer(500.0F)).start();
    }

    @Override
    public void initGui() {
        super.initGui();
        double configuredScale = getConfiguredGuiScale();

        this.initializingGui = true;
        for (CategoryComponent categoryComponent : categories) {
            categoryComponent.setScreenSize(this.width, this.height);
            if (categoryComponent.category == Module.category.profiles) {
                categoryComponent.reloadModules(true);
            } else if (categoryComponent.category == Module.category.scripts) {
                categoryComponent.reloadModules(false);
            } else {
                categoryComponent.reloadModules();
            }
        }
        this.initializingGui = false;

        this.searchResultComponents.clear();
        this.commandLineInput = new GuiTextField(1, this.mc.fontRendererObj, 22, this.height - 100, 150, 20);
        this.commandLineInput.setMaxStringLength(256);
        this.searchInput = new ClickGuiTextField("Search", 48, 1.0f, false);
        this.searchInput.setText(searchQuery);
        if (searchMode) {
            this.searchInput.setFocused(true);
            updateSearchResults();
        } else {
            this.searchInput.setFocused(false);
        }

        this.buttonList.add(this.commandLineSend = new GuiButtonExt(2, 22, this.height - 70, 150, 20, "Send"));
        this.commandLineSend.visible = CommandLine.opened;

        this.focusOpenCategoryOnLayout = true;
        updateLayout();
    }

    private void updateLayout() {
        float availableWidth = Math.max(1.0f, this.width);
        float availableHeight = Math.max(1.0f, this.height);
        float usableWidth = Math.max(1.0f, availableWidth - STRIP_MARGIN * 2.0f);

        float allColumnsWidth = (usableWidth - Math.max(0, categories.size() - 1) * COLUMN_GAP)
                / Math.max(1, categories.size());
        if (allColumnsWidth >= 70.0f) {
            this.compactColumnWidth = allColumnsWidth;
        } else {
            this.compactColumnWidth = Math.max(92.0f, Math.min(180.0f, usableWidth / 8.0f));
        }
        this.compactColumnWidth = Math.min(this.compactColumnWidth, usableWidth);
        this.expandedColumnWidth = Math.max(260.0f, Math.min(360.0f, usableWidth * 0.42f));
        this.expandedColumnWidth = Math.min(this.expandedColumnWidth, usableWidth);
        float columnTop = columnTop();
        this.columnHeight = Math.max(40.0f,
                availableHeight - columnTop - CategoryComponent.HEADER_HEIGHT - BOTTOM_MARGIN);

        float totalWidth = 0.0f;
        for (CategoryComponent category : categories) {
            totalWidth += columnWidthFor(category) + COLUMN_GAP;
        }
        this.stripWidth = categories.isEmpty() ? 0.0f : totalWidth - COLUMN_GAP;
        this.stripMaxOffset = Math.max(0.0f, this.stripWidth - usableWidth);

        if (this.focusOpenCategoryOnLayout) {
            this.focusOpenCategoryOnLayout = false;
            for (CategoryComponent category : categories) {
                if (category.hasOpenModule()) {
                    category.focusOpenModule();
                    if (this.focusCategory == null) {
                        this.focusCategory = category;
                    }
                }
            }
        }
        if (this.focusCategory != null && categories.contains(this.focusCategory)) {
            float baseX = STRIP_MARGIN;
            for (CategoryComponent category : categories) {
                if (category == this.focusCategory) {
                    break;
                }
                baseX += columnWidthFor(category) + COLUMN_GAP;
            }
            float focusedWidth = columnWidthFor(this.focusCategory);
            float screenRight = STRIP_MARGIN + usableWidth;
            float focusedRight = baseX + focusedWidth + this.stripOffset;
            if (focusedRight > screenRight) {
                this.stripOffset -= focusedRight - screenRight;
            }
            float focusedLeft = baseX + this.stripOffset;
            if (focusedLeft < STRIP_MARGIN) {
                this.stripOffset += STRIP_MARGIN - focusedLeft;
            }
            this.focusCategory = null;
        }
        this.stripOffset = Math.max(-this.stripMaxOffset, Math.min(0.0f, this.stripOffset));

        float columnX = STRIP_MARGIN + this.stripOffset;
        for (CategoryComponent category : categories) {
            float width = columnWidthFor(category);
            category.setViewport(columnX, columnTop + CategoryComponent.HEADER_HEIGHT,
                    width, this.columnHeight);
            category.opened = !searchMode;
            columnX += width + COLUMN_GAP;
        }

        float searchWidth = Math.min(360.0f, usableWidth);
        float searchHeight = Math.max(40.0f,
                availableHeight - SEARCH_TOP - CategoryComponent.HEADER_HEIGHT - BOTTOM_MARGIN);
        searchResultsCategory.setViewport(STRIP_MARGIN, SEARCH_TOP + CategoryComponent.HEADER_HEIGHT,
                searchWidth, searchHeight);
        searchResultsCategory.opened = searchMode;

        this.searchFieldX = STRIP_MARGIN;
        this.searchFieldY = 6.0f;
        this.searchFieldWidth = Math.min(300.0f, usableWidth);

        this.stripBarX = STRIP_MARGIN;
        this.stripBarY = availableHeight - 6.0f;
        this.stripBarWidth = usableWidth;
        this.stripBarHeight = 2.0f;
        if (this.stripWidth > 0.0f) {
            float visibleRatio = Math.min(1.0f, usableWidth / this.stripWidth);
            this.stripThumbWidth = Math.min(this.stripBarWidth,
                    Math.max(20.0f, this.stripBarWidth * visibleRatio));
        } else {
            this.stripThumbWidth = this.stripBarWidth;
        }
    }

    private float columnWidthFor(CategoryComponent category) {
        return category.hasOpenModule() ? this.expandedColumnWidth : this.compactColumnWidth;
    }

    private List<CategoryComponent> allCategories() {
        List<CategoryComponent> all = new ArrayList<CategoryComponent>(categories);
        if (searchResultsCategory != null) {
            all.add(searchResultsCategory);
        }
        return all;
    }

    private List<CategoryComponent> visibleCategories() {
        if (searchMode) {
            return Collections.singletonList(searchResultsCategory);
        }
        return categories;
    }

    private void updateSearchResults() {
        String query = searchQuery == null ? "" : searchQuery.trim();
        List<ModuleComponent> results = new ArrayList<ModuleComponent>();
        for (CategoryComponent category : categories) {
            for (ModuleComponent module : category.getModules()) {
                if (module.mod == null) {
                    continue;
                }
                if (!query.isEmpty() && !module.matchesFilter(query)) {
                    continue;
                }
                ModuleComponent result = searchResultComponents.get(module.mod);
                if (result == null) {
                    result = new ModuleComponent(module.mod, searchResultsCategory, 0.0f);
                    searchResultComponents.put(module.mod, result);
                }
                results.add(result);
            }
        }
        results.sort(Comparator.comparing(module -> module.mod.getName(), String.CASE_INSENSITIVE_ORDER));
        searchResultsCategory.setSearchModules(results);
        searchResultsCategory.setDisplayName(query.isEmpty() ? "Search" : "Search: " + query);
    }

    public void onCategoryModulesReloaded(CategoryComponent category) {
        if (this.initializingGui || this.mc == null || this.mc.currentScreen != this) {
            return;
        }
        if (category.hasOpenModule()) {
            category.focusOpenModule();
            this.focusCategory = category;
        }
        updateLayout();
    }

    // ---------------------------------------------------------------- rendering

    private void drawBackdrop() {
        if (Gui.backgroundBlur != null && Gui.backgroundBlur.getInput() != 0) {
            BlurUtils.prepareBlur();
            RoundedUtils.drawRound(0, 0, this.actualScreenWidth, this.actualScreenHeight, 0.0f, true, Color.black);
            float inputToRange = (float) (3 * ((Gui.backgroundBlur.getInput() + 35) / 100));
            BlurUtils.blurEnd(2, this.blurSmooth.getValueFloat(0, inputToRange, 1));
        }
        if (Gui.darkBackground != null && Gui.darkBackground.isToggled()) {
            drawRect(0, 0, this.actualScreenWidth, this.actualScreenHeight,
                    (int) (this.backgroundFade.getValueFloat(0.0F, 0.68F, 2) * 255.0F) << 24);
        }
    }

    private static boolean isBrandVisible() {
        return Gui.removeWatermark == null || !Gui.removeWatermark.isToggled();
    }

    private static float columnTop() {
        return isBrandVisible() ? BRANDED_COLUMN_TOP : COLUMN_TOP;
    }

    private void drawBrand() {
        if (!isBrandVisible()) {
            return;
        }
        ResourceLocation logo = RenderUtils.getIcon(BRAND_LOGO_PATH);
        int logoWidth = Math.round(BRAND_LOGO_WIDTH);
        float textX = STRIP_MARGIN;
        if (logo != null) {
            RenderUtils.smoothIcon(logo);
            RenderUtils.drawIcon(logo, STRIP_MARGIN, BRAND_TOP + (BRAND_HEIGHT - BRAND_LOGO_HEIGHT) / 2.0f,
                    logoWidth, Math.round(BRAND_LOGO_HEIGHT), ClickGuiTheme.ACCENT);
            textX += logoWidth + 7.0f;
        }
        RavenFontRenderer renderer = ClickGuiTheme.brand();
        float textY = ClickGuiTheme.textY(BRAND_TOP, BRAND_HEIGHT, renderer);
        renderer.drawString("Raven", textX, textY, ClickGuiTheme.HEADER_TEXT, false);
        renderer.drawString("V+", textX + renderer.getStringWidth("Raven"), textY, ClickGuiTheme.ACCENT, false);
    }

    private void drawSearchField() {
        RenderUtils.drawRect(this.searchFieldX, this.searchFieldY,
                this.searchFieldX + this.searchFieldWidth, this.searchFieldY + SEARCH_FIELD_HEIGHT,
                ClickGuiTheme.INPUT);
        RenderUtils.drawRect(this.searchFieldX, this.searchFieldY + SEARCH_FIELD_HEIGHT - 1.0f,
                this.searchFieldX + this.searchFieldWidth, this.searchFieldY + SEARCH_FIELD_HEIGHT,
                this.searchInput != null && this.searchInput.isFocused()
                        ? ClickGuiTheme.ACCENT : ClickGuiTheme.INPUT_BORDER);
        if (this.searchInput != null) {
            this.searchInput.render(this.searchFieldX + 2.0f, this.searchFieldY + 1.0f,
                    this.searchFieldX + this.searchFieldWidth - 2.0f,
                    this.searchFieldY + SEARCH_FIELD_HEIGHT - 1.0f);
            this.searchInput.tickCursor();
        }
    }

    private void drawStripScrollbar() {
        if (this.stripMaxOffset <= 0.5f) {
            return;
        }
        RenderUtils.drawRect(this.stripBarX, this.stripBarY,
                this.stripBarX + this.stripBarWidth, this.stripBarY + this.stripBarHeight,
                ClickGuiTheme.withAlpha(ClickGuiTheme.TEXT, 36));
        float thumbX = getStripThumbX();
        RenderUtils.drawRect(thumbX, this.stripBarY, thumbX + this.stripThumbWidth,
                this.stripBarY + this.stripBarHeight,
                ClickGuiTheme.withAlpha(ClickGuiTheme.ACCENT, this.draggingStrip ? 220 : 150));
    }

    private float getStripThumbX() {
        if (this.stripMaxOffset <= 0.0f) {
            return this.stripBarX;
        }
        float travel = Math.max(0.0f, this.stripBarWidth - this.stripThumbWidth);
        float ratio = Math.max(0.0f, Math.min(1.0f, -this.stripOffset / this.stripMaxOffset));
        return this.stripBarX + travel * ratio;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int logicalMouseX = toLogicalCoordinate(mouseX);
        int logicalMouseY = toLogicalCoordinate(mouseY);
        updateLayout();

        drawBackdrop();

        GlStateManager.pushMatrix();
        GlStateManager.scale(getRenderScale(), getRenderScale(), 1.0D);

        if (searchMode) {
            drawSearchField();
            searchResultsCategory.renderColumn(logicalMouseX, logicalMouseY);
            if (searchResultsCategory.getModules().isEmpty()) {
                ClickGuiTheme.label().drawString("No modules found",
                        searchResultsCategory.getX() + 10.0f,
                        searchResultsCategory.getViewportTop() + 9.0f,
                        ClickGuiTheme.TEXT_MUTED, false);
            }
        } else {
            drawBrand();
            for (CategoryComponent category : categories) {
                category.renderColumn(logicalMouseX, logicalMouseY);
            }
            drawStripScrollbar();
        }

        GL11.glColor3f(1.0f, 1.0f, 1.0f);
        if (CommandLine.opened) {
            drawCommandLine(partialTicks);
        }

        GlStateManager.popMatrix();
    }

    private void drawCommandLine(float partialTicks) {
        if (!this.commandLineSend.visible) {
            this.commandLineSend.visible = true;
        }
        int width = CommandLine.animate.isToggled() ? CommandLine.animation.getValueInt(0, 200, 2) : 200;
        if (CommandLine.closed) {
            width = 200 - width;
            if (width == 0) {
                CommandLine.closed = false;
                CommandLine.opened = false;
                this.commandLineSend.visible = false;
            }
        }
        drawRect(0, 0, width, this.height, -1089466352);
        this.drawHorizontalLine(0, width - 1, (this.height - 345), -1);
        this.drawHorizontalLine(0, width - 1, (this.height - 115), -1);
        drawRect(width - 1, 0, width, this.height, -1);
        CommandHandler.renderCommandOutput(this.fontRendererObj, this.height, width, this.sr.getScaleFactor());
        int inputX = width - 178;
        this.commandLineInput.xPosition = inputX;
        this.commandLineSend.xPosition = inputX;
        this.commandLineInput.drawTextBox();
        super.drawScreen(0, 0, partialTicks);
    }

    // ------------------------------------------------------------------- input

    private boolean isOverSearchField(int mouseX, int mouseY) {
        return mouseX >= this.searchFieldX && mouseX <= this.searchFieldX + this.searchFieldWidth
                && mouseY >= this.searchFieldY && mouseY <= this.searchFieldY + SEARCH_FIELD_HEIGHT;
    }

    private boolean isOverStripScrollbar(int mouseX, int mouseY) {
        return this.stripMaxOffset > 0.5f
                && mouseX >= this.stripBarX - 2.0f && mouseX <= this.stripBarX + this.stripBarWidth + 2.0f
                && mouseY >= this.stripBarY - 4.0f && mouseY <= this.stripBarY + 6.0f;
    }

    private void beginStripDrag(int mouseX, int mouseY) {
        this.draggingStrip = true;
        float thumbX = getStripThumbX();
        if (mouseX >= thumbX && mouseX <= thumbX + this.stripThumbWidth) {
            this.stripGrabOffset = mouseX - thumbX;
        } else {
            this.stripGrabOffset = this.stripThumbWidth / 2.0f;
            updateStripFromBar(mouseX);
        }
    }

    private void updateStripFromBar(int mouseX) {
        float travel = Math.max(1.0f, this.stripBarWidth - this.stripThumbWidth);
        float ratio = Math.max(0.0f, Math.min(1.0f,
                (mouseX - this.stripGrabOffset - this.stripBarX) / travel));
        this.stripOffset = -ratio * this.stripMaxOffset;
    }

    private CategoryComponent categoryAt(int mouseX, int mouseY) {
        for (CategoryComponent category : visibleCategories()) {
            if (category.overHeader(mouseX, mouseY) || category.overCategory(mouseX, mouseY)) {
                return category;
            }
        }
        return null;
    }

    private void openSearch() {
        unfocusFocusedTextInput();
        cancelActiveBinds(categories);
        this.searchMode = true;
        updateSearchResults();
        updateLayout();
        if (this.searchInput != null) {
            this.searchInput.setFocused(true);
        }
    }

    private void closeSearch() {
        unfocusFocusedTextInput();
        cancelActiveBinds(Collections.singletonList(searchResultsCategory));
        for (ModuleComponent module : searchResultsCategory.getModules()) {
            module.onGuiClosed();
            module.closeSettings();
        }
        this.searchMode = false;
        this.searchQuery = "";
        if (this.searchInput != null) {
            this.searchInput.setText("");
            this.searchInput.setFocused(false);
        }
        this.focusOpenCategoryOnLayout = true;
        updateLayout();
    }

    private void cancelActiveBinds(List<CategoryComponent> scopes) {
        for (CategoryComponent category : scopes) {
            for (ModuleComponent module : category.getModules()) {
                for (keystrokesmod.clickgui.components.Component component : module.settings) {
                    if (component instanceof BindComponent && ((BindComponent) component).isBinding) {
                        ((BindComponent) component).isBinding = false;
                    }
                }
            }
        }
    }

    // NOTE: GuiScreen hands mouseClicked/mouseReleased/mouseClickMove coordinates in this.width
    // space, while drawScreen is called with ScaledResolution coordinates. Only drawScreen needs
    // the render-scale conversion below.
    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        updateLayout();
        if (CommandLine.opened) {
            this.commandLineInput.mouseClicked(mouseX, mouseY, mouseButton);
            super.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (searchMode) {
            if (isOverSearchField(mouseX, mouseY)) {
                unfocusFocusedTextInput();
                if (this.searchInput != null) {
                    this.searchInput.setFocused(true);
                    this.searchInput.placeCaretAt(mouseX, this.searchFieldX,
                            this.searchFieldX + this.searchFieldWidth);
                }
                return;
            }
            if (searchResultsCategory.overHeader(mouseX, mouseY)
                    || searchResultsCategory.overCategory(mouseX, mouseY)) {
                if (this.searchInput != null) {
                    this.searchInput.setFocused(false);
                }
                ModuleComponent clickedModule = searchResultsCategory.moduleAtHeader(mouseX, mouseY);
                if (clickedModule != null) {
                    unfocusFocusedTextInput();
                    cancelActiveBinds(Collections.singletonList(searchResultsCategory));
                }
                boolean handled = searchResultsCategory.mouseClicked(mouseX, mouseY, mouseButton);
                if (!handled) {
                    unfocusFocusedTextInput();
                    enforceSingleFocusedTextInput(null);
                } else if (mouseButton == 1 && clickedModule != null && clickedModule.isOpened()) {
                    searchResultsCategory.focusModule(clickedModule);
                    updateLayout();
                }
                return;
            }
            if (this.searchInput != null) {
                this.searchInput.setFocused(false);
            }
            unfocusFocusedTextInput();
            enforceSingleFocusedTextInput(null);
            super.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (mouseButton == 0 && isOverStripScrollbar(mouseX, mouseY)) {
            beginStripDrag(mouseX, mouseY);
            return;
        }

        CategoryComponent category = categoryAt(mouseX, mouseY);
        if (category != null) {
            boolean wasOpen = category.hasOpenModule();
            ModuleComponent clickedModule = category.moduleAtHeader(mouseX, mouseY);
            if (clickedModule != null) {
                unfocusFocusedTextInput();
                cancelActiveBinds(visibleCategories());
            }
            if (!category.mouseClicked(mouseX, mouseY, mouseButton)) {
                unfocusFocusedTextInput();
                enforceSingleFocusedTextInput(null);
            } else if (clickedModule != null && clickedModule.isOpened()) {
                category.focusModule(clickedModule);
                this.focusCategory = category;
                updateLayout();
            } else if (!wasOpen && category.hasOpenModule()) {
                this.focusCategory = category;
                updateLayout();
            }
            return;
        }

        unfocusFocusedTextInput();
        enforceSingleFocusedTextInput(null);
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        this.draggingStrip = false;
        for (CategoryComponent category : allCategories()) {
            category.mouseReleased(mouseX, mouseY, button);
        }
        if (pendingScaleRefresh) {
            pendingScaleRefresh = false;
            refreshLayoutForConfiguredScale();
        }
    }

    @Override
    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (this.draggingStrip) {
            updateStripFromBar(mouseX);
            return;
        }
        for (CategoryComponent category : allCategories()) {
            category.mouseClickMove(mouseX, mouseY, clickedMouseButton);
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getDWheel();
        if (wheel == 0) {
            return;
        }
        int mouseX = Mouse.getEventX() * this.width / mc.displayWidth;
        int mouseY = this.height - Mouse.getEventY() * this.height / mc.displayHeight - 1;
        updateLayout();

        for (CategoryComponent category : visibleCategories()) {
            if (category.overViewport(mouseX, mouseY)
                    && category.onScroll(wheel, mouseX, mouseY)) {
                return;
            }
        }

        if (!searchMode && this.stripMaxOffset > 0.5f) {
            float step = (wheel / 120.0f) * (this.compactColumnWidth + COLUMN_GAP) * 0.75f;
            this.stripOffset = Math.max(-this.stripMaxOffset, Math.min(0.0f, this.stripOffset + step));
        }
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (CommandLine.opened && this.commandLineInput != null) {
            if (keyCode == Keyboard.KEY_RETURN) {
                CommandHandler.runCommand(this.commandLineInput.getText());
                this.commandLineInput.setText("");
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                this.commandLineInput.setFocused(false);
                if (ModuleManager.commandLine != null) {
                    ModuleManager.commandLine.disable();
                }
                return;
            }
            this.commandLineInput.textboxKeyTyped(typedChar, keyCode);
            return;
        }

        if (searchInput != null && searchInput.isFocused()) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                closeSearch();
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN) {
                searchInput.setFocused(false);
                return;
            }
            if (searchInput.textboxKeyTyped(typedChar, keyCode)) {
                searchQuery = searchInput.getText();
                searchMode = true;
                updateSearchResults();
            }
            return;
        }

        if (keyCode == Keyboard.KEY_F
                && (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))) {
            openSearch();
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            FocusableTextComponent activeTextInput = getActiveFocusedTextInput();
            if (activeTextInput != null) {
                activeTextInput.unfocusTextInput();
                return;
            }
            if (searchMode && !binding()) {
                closeSearch();
                return;
            }
            if (!binding()) {
                this.mc.displayGuiScreen(null);
                return;
            }
        }

        for (CategoryComponent category : visibleCategories()) {
            for (ModuleComponent module : category.getModules()) {
                module.keyTyped(typedChar, keyCode);
            }
        }
    }

    @Override
    public void onGuiClosed() {
        this.draggingStrip = false;
        if (this.searchInput != null) {
            this.searchInput.setFocused(false);
        }
        for (CategoryComponent category : allCategories()) {
            for (ModuleComponent module : category.getModules()) {
                module.onGuiClosed();
            }
            category.onGuiClosed();
        }
        if (this.commandLineInput != null) {
            this.commandLineInput.setFocused(false);
        }
        if (Settings.loadGuiPositions == null || !Settings.loadGuiPositions.isToggled()) {
            this.searchMode = false;
            this.searchQuery = "";
            this.stripOffset = 0.0f;
            if (this.searchInput != null) {
                this.searchInput.setText("");
            }
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void setWorldAndResolution(Minecraft minecraft, final int width, final int height) {
        this.mc = minecraft;
        this.itemRender = minecraft.getRenderItem();
        this.fontRendererObj = minecraft.fontRendererObj;
        refreshScaledResolution();
        if (!MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.InitGuiEvent.Pre(this, this.buttonList))) {
            this.buttonList.clear();
            this.initGui();
        }
        MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.InitGuiEvent.Post(this, this.buttonList));
    }

    public void actionPerformed(GuiButton button) {
        if (button == this.commandLineSend) {
            CommandHandler.runCommand(this.commandLineInput.getText());
            this.commandLineInput.setText("");
        }
    }

    // -------------------------------------------------------------- compatibility

    private boolean binding() {
        for (CategoryComponent category : visibleCategories()) {
            for (ModuleComponent module : category.getModules()) {
                for (keystrokesmod.clickgui.components.Component component : module.settings) {
                    if (component instanceof BindComponent && ((BindComponent) component).isBinding) {
                        return true;
                    }
                    if (component instanceof FocusableTextComponent && ((FocusableTextComponent) component).isTextInputFocused()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean unfocusFocusedTextInput() {
        for (CategoryComponent category : visibleCategories()) {
            for (ModuleComponent module : category.getModules()) {
                for (keystrokesmod.clickgui.components.Component component : module.settings) {
                    if (component instanceof FocusableTextComponent) {
                        FocusableTextComponent textComponent = (FocusableTextComponent) component;
                        if (textComponent.isTextInputFocused()) {
                            textComponent.unfocusTextInput();
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private FocusableTextComponent getActiveFocusedTextInput() {
        FocusableTextComponent active = null;
        for (CategoryComponent category : visibleCategories()) {
            for (ModuleComponent module : category.getModules()) {
                for (keystrokesmod.clickgui.components.Component component : module.settings) {
                    if (component instanceof FocusableTextComponent) {
                        FocusableTextComponent textComponent = (FocusableTextComponent) component;
                        if (textComponent.isTextInputFocused()) {
                            if (active == null) {
                                active = textComponent;
                            } else {
                                textComponent.unfocusTextInput();
                            }
                        }
                    }
                }
            }
        }
        return active;
    }

    private void enforceSingleFocusedTextInput(FocusableTextComponent keep) {
        for (CategoryComponent category : visibleCategories()) {
            for (ModuleComponent module : category.getModules()) {
                for (keystrokesmod.clickgui.components.Component component : module.settings) {
                    if (component instanceof FocusableTextComponent) {
                        FocusableTextComponent textComponent = (FocusableTextComponent) component;
                        if (textComponent != keep && textComponent.isTextInputFocused()) {
                            textComponent.unfocusTextInput();
                        }
                    }
                }
            }
        }
    }

    public void onSliderChange() {
        for (CategoryComponent category : visibleCategories()) {
            for (ModuleComponent module : category.getModules()) {
                module.onSliderChange();
            }
        }
    }

    public void requestScaleRefresh() {
        this.pendingScaleRefresh = true;
    }

    public void refreshAfterProfileLoad() {
        if (mc == null) {
            mc = Minecraft.getMinecraft();
        }
        refreshLayoutForConfiguredScale();
    }

    private void refreshLayoutForConfiguredScale() {
        refreshScaledResolution();
        for (CategoryComponent categoryComponent : categories) {
            categoryComponent.setScreenSize(this.width, this.height);
        }
        this.buttonList.clear();
        initGui();
    }

    private void refreshScaledResolution() {
        this.sr = new ScaledResolution(mc);
        this.actualScreenWidth = this.sr.getScaledWidth();
        this.actualScreenHeight = this.sr.getScaledHeight();

        double targetScaleFactor = getTargetGuiScaleFactor();
        this.width = Math.max(1, MathHelper.ceiling_double_int((double) mc.displayWidth / targetScaleFactor));
        this.height = Math.max(1, MathHelper.ceiling_double_int((double) mc.displayHeight / targetScaleFactor));
    }

    private int getMaximumGuiScaleFactor() {
        int scaleFactor = 1;
        while (mc.displayWidth / (scaleFactor + 1) >= 320 && mc.displayHeight / (scaleFactor + 1) >= 240) {
            ++scaleFactor;
        }
        if (mc.isUnicode() && scaleFactor % 2 != 0 && scaleFactor != 1) {
            --scaleFactor;
        }
        return scaleFactor;
    }

    private double getTargetGuiScaleFactor() {
        // Old "Normal" mode forced Minecraft guiScale=2, so treat 1.0x as that baseline.
        return Math.max(1.0D, Math.min(getMaximumGuiScaleFactor(), getConfiguredGuiScale() * 2.0D));
    }

    private int toLogicalCoordinate(int coordinate) {
        return (int) Math.floor(coordinate / getRenderScale());
    }

    private double getRenderScale() {
        return actualScreenWidth <= 0 || width <= 0 ? 1.0D : (double) actualScreenWidth / (double) width;
    }

    public static double getActiveRenderScale() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.currentScreen instanceof ClickGui ? ((ClickGui) minecraft.currentScreen).getRenderScale() : 1.0D;
    }

    private double getConfiguredGuiScale() {
        return Gui.getClickGuiScale();
    }
}
