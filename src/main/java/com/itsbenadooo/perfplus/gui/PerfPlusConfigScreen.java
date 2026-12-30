package com.itsbenadooo.perfplus.gui;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.compat.FoStackDetector;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Zero-dependency vanilla configuration screen opened from Mod Menu.
 * Features three tabs: Performance, Bug Fixes, and Fabulously Optimized Stack status.
 */
public final class PerfPlusConfigScreen extends Screen {
    private static final int[] UNFOCUSED_FPS_STEPS = {1, 5, 10, 15, 20, 30, 60, 120};
    private static final int[] MINIMIZED_FPS_STEPS = {1, 5, 10, 15, 30, 60};
    private static final int[] MENU_FPS_STEPS = {15, 30, 45, 60, 90, 120, 144, 240, 260};
    private static final float[] PERCENT_STEPS = {0.0f, 0.25f, 0.5f, 0.75f, 1.0f};
    private static final double[] PARTICLE_DIST_STEPS = {16.0, 24.0, 32.0, 48.0, 64.0, 96.0, 128.0};
    private static final int[] PARTICLE_CAP_STEPS = {60, 100, 160, 250, 500, 1000};
    private static final double[] SHADOW_DIST_STEPS = {8.0, 16.0, 24.0, 32.0, 48.0, 64.0, 96.0};
    private static final double[] LABEL_DIST_STEPS = {16.0, 24.0, 32.0, 40.0, 64.0, 96.0, 128.0};
    private static final double[] BLOCK_ENTITY_DIST_STEPS = {24.0, 32.0, 48.0, 64.0, 96.0, 128.0};
    private static final int FO_PAGE_SIZE = 7;
    private static final int CONTENT_TOP = 54;

    private final Screen parent;
    private final PerfPlusConfig draft;
    private final List<ScrollEntry> scrollEntries = new ArrayList<>();
    private Tab activeTab = Tab.PERFORMANCE;
    private int foPage = 0;
    private int scrollY = 0;
    private int maxScrollY = 0;

    public PerfPlusConfigScreen(Screen parent) {
        super(Text.translatable("perfplus.title"));
        this.parent = parent;
        this.draft = PerfPlusClient.getConfig().sanitizedCopy();
    }

    @Override
    protected void init() {
        this.clearChildren();
        this.scrollEntries.clear();
        this.maxScrollY = 0;

        int centerX = this.width / 2;
        int tabY = 30;
        int gap = 6;
        int tabW = Math.min(100, Math.max(60, (this.width - 24 - gap * 2) / 3));
        int totalTabW = tabW * 3 + gap * 2;
        int tabStartX = centerX - totalTabW / 2;

        ButtonWidget perfTab = ButtonWidget.builder(Text.translatable("perfplus.tab.performance"), b -> switchTab(Tab.PERFORMANCE))
                .dimensions(tabStartX, tabY, tabW, 20)
                .build();
        perfTab.active = activeTab != Tab.PERFORMANCE;
        this.addDrawableChild(perfTab);

        ButtonWidget fixTab = ButtonWidget.builder(Text.translatable("perfplus.tab.bugfixes"), b -> switchTab(Tab.BUGFIXES))
                .dimensions(tabStartX + tabW + gap, tabY, tabW, 20)
                .build();
        fixTab.active = activeTab != Tab.BUGFIXES;
        this.addDrawableChild(fixTab);

        ButtonWidget foTab = ButtonWidget.builder(Text.translatable("perfplus.tab.fostack"), b -> switchTab(Tab.FO_STACK))
                .dimensions(tabStartX + (tabW + gap) * 2, tabY, tabW, 20)
                .build();
        foTab.active = activeTab != Tab.FO_STACK;
        this.addDrawableChild(foTab);

        switch (activeTab) {
            case PERFORMANCE -> initPerformanceTab(centerX);
            case BUGFIXES -> initBugFixesTab(centerX);
            case FO_STACK -> initFoStackTab(centerX);
        }
        updateScrollLayout();

        int footerY = this.height - 28;
        int footerGap = 6;
        int sideBtnW = Math.min(98, Math.max(60, (this.width - 24 - footerGap * 2) / 3));
        int midBtnW = Math.min(100, Math.max(60, sideBtnW + 2));
        int totalFooterW = sideBtnW * 2 + midBtnW + footerGap * 2;
        int footerStartX = centerX - totalFooterW / 2;
        this.addDrawableChild(ButtonWidget.builder(Text.translatable("perfplus.button.reset"), b -> {
            PerfPlusConfig defaults = new PerfPlusConfig();
            copyInto(defaults, this.draft);
            this.init();
        }).dimensions(footerStartX, footerY, sideBtnW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("perfplus.button.save"), b -> {
            PerfPlusClient.setConfig(this.draft);
            this.close();
        }).dimensions(footerStartX + sideBtnW + footerGap, footerY, midBtnW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("perfplus.button.cancel"), b -> this.close())
                .dimensions(footerStartX + sideBtnW + midBtnW + footerGap * 2, footerY, sideBtnW, 20).build());
    }

    private void initPerformanceTab(int centerX) {
        int rowW = Math.min(192, Math.max(120, (this.width - 24 - 8) / 2));
        int colLeft = centerX - rowW - 4;
        int colRight = centerX + 4;
        int rowH = 20;
        int y = 56;
        int stepY = 22;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.dynamicFpsEnabled",
                draft.dynamicFpsEnabled, v -> draft.dynamicFpsEnabled = v);
        addIntCycle(colRight, y, rowW, rowH, "perfplus.option.unfocusedFpsLimit",
                "perfplus.value.fps", draft.unfocusedFpsLimit, UNFOCUSED_FPS_STEPS,
                v -> draft.unfocusedFpsLimit = v);
        y += stepY;

        addIntCycle(colLeft, y, rowW, rowH, "perfplus.option.minimizedFpsLimit",
                "perfplus.value.fps", draft.minimizedFpsLimit, MINIMIZED_FPS_STEPS,
                v -> draft.minimizedFpsLimit = v);
        addIntCycle(colRight, y, rowW, rowH, "perfplus.option.idleMenuFpsLimit",
                "perfplus.value.fps", draft.idleMenuFpsLimit, MENU_FPS_STEPS,
                v -> draft.idleMenuFpsLimit = v);
        y += stepY;

        addPercentCycle(colLeft, y, rowW, rowH, "perfplus.option.unfocusedVolumeMultiplier",
                draft.unfocusedVolumeMultiplier, v -> draft.unfocusedVolumeMultiplier = v);
        addToggle(colRight, y, rowW, rowH, "perfplus.option.minimizedMute",
                draft.minimizedMute, v -> draft.minimizedMute = v);
        y += stepY;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.particleOptimizationEnabled",
                draft.particleOptimizationEnabled, v -> draft.particleOptimizationEnabled = v);
        addDoubleCycle(colRight, y, rowW, rowH, "perfplus.option.maxParticleDistance",
                "perfplus.value.blocks", draft.maxParticleDistance, PARTICLE_DIST_STEPS,
                v -> draft.maxParticleDistance = v);
        y += stepY;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.reduceParticlesWhenUnfocused",
                draft.reduceParticlesWhenUnfocused, v -> draft.reduceParticlesWhenUnfocused = v);
        addPercentCycle(colRight, y, rowW, rowH, "perfplus.option.ambientParticleRate",
                draft.ambientParticleRate, v -> draft.ambientParticleRate = v);
        y += stepY;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.shadowCullingEnabled",
                draft.shadowCullingEnabled, v -> draft.shadowCullingEnabled = v);
        addDoubleCycle(colRight, y, rowW, rowH, "perfplus.option.maxEntityShadowDistance",
                "perfplus.value.blocks", draft.maxEntityShadowDistance, SHADOW_DIST_STEPS,
                v -> draft.maxEntityShadowDistance = v);
        y += stepY;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.entityLabelCullingEnabled",
                draft.entityLabelCullingEnabled, v -> draft.entityLabelCullingEnabled = v);
        addDoubleCycle(colRight, y, rowW, rowH, "perfplus.option.maxEntityLabelDistance",
                "perfplus.value.blocks", draft.maxEntityLabelDistance, LABEL_DIST_STEPS,
                v -> draft.maxEntityLabelDistance = v);
        y += stepY;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.blockEntityCullingEnabled",
                draft.blockEntityCullingEnabled, v -> draft.blockEntityCullingEnabled = v);
        addDoubleCycle(colRight, y, rowW, rowH, "perfplus.option.maxBlockEntityDistance",
                "perfplus.value.blocks", draft.maxBlockEntityDistance, BLOCK_ENTITY_DIST_STEPS,
                v -> draft.maxBlockEntityDistance = v);
        y += stepY;

        addToggle(colLeft, y, rowW, rowH, "perfplus.option.adaptiveFrameSmoothing",
                draft.adaptiveFrameSmoothing, v -> draft.adaptiveFrameSmoothing = v);
        y += stepY;

        addIntCycle(colLeft, y, rowW, rowH, "perfplus.option.maxAmbientParticlesPerSecond",
                "perfplus.value.persec", draft.maxAmbientParticlesPerSecond, PARTICLE_CAP_STEPS,
                v -> draft.maxAmbientParticlesPerSecond = v);
        ButtonWidget maxFpsBtn = ButtonWidget.builder(Text.translatable("perfplus.button.maxfps"), b -> {
            copyInto(PerfPlusConfig.maxFpsPreset(), this.draft);
            this.init();
        }).dimensions(colRight, y, rowW, rowH).tooltip(Tooltip.of(Text.translatable("perfplus.button.maxfps.tooltip"))).build();
        addScrollableWidget(maxFpsBtn, y);
        finishScrollContent(y + rowH);
    }

    private void initBugFixesTab(int centerX) {
        int w = Math.min(300, Math.max(160, this.width - 24));
        int x = centerX - w / 2;
        int h = 20;
        int y = 62;
        int stepY = 24;

        addToggle(x, y, w, h, "perfplus.option.fixSpectatorBlockBreakEffects",
                draft.fixSpectatorBlockBreakEffects, v -> draft.fixSpectatorBlockBreakEffects = v);
        y += stepY;

        addToggle(x, y, w, h, "perfplus.option.fixLinuxChatKeyLeak",
                draft.fixLinuxChatKeyLeak, v -> draft.fixLinuxChatKeyLeak = v);
        y += stepY;

        addToggle(x, y, w, h, "perfplus.option.fixUnfocusedVolumeLeak",
                draft.fixUnfocusedVolumeLeak, v -> draft.fixUnfocusedVolumeLeak = v);
        y += stepY;

        addToggle(x, y, w, h, "perfplus.option.respectCompanionMods",
                draft.respectCompanionMods, v -> draft.respectCompanionMods = v);
        finishScrollContent(y + h);
    }

    private void initFoStackTab(int centerX) {
        int totalPages = getFoTotalPages();
        foPage = Math.max(0, Math.min(foPage, totalPages - 1));
        int navY = this.height - 54;

        ButtonWidget prev = ButtonWidget.builder(Text.translatable("perfplus.button.prev"), b -> {
            if (foPage > 0) {
                foPage--;
                this.init();
            }
        }).dimensions(centerX - 104, navY, 96, 20).build();
        prev.active = foPage > 0;
        this.addDrawableChild(prev);

        ButtonWidget next = ButtonWidget.builder(Text.translatable("perfplus.button.next"), b -> {
            if (foPage + 1 < totalPages) {
                foPage++;
                this.init();
            }
        }).dimensions(centerX + 8, navY, 96, 20).build();
        next.active = foPage + 1 < totalPages;
        this.addDrawableChild(next);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.maxScrollY > 0 && activeTab != Tab.FO_STACK) {
            this.scrollY = Math.max(0, Math.min(this.maxScrollY, this.scrollY - (int) Math.round(verticalAmount * 16.0)));
            updateScrollLayout();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFFFF);

        if (activeTab == Tab.FO_STACK) {
            renderFoStackRows(context);
        } else if (this.maxScrollY > 0) {
            int bottom = getContentBottom();
            int trackH = Math.max(16, bottom - CONTENT_TOP);
            int barX = this.width - 8;
            context.fill(barX, CONTENT_TOP, barX + 4, bottom, 0x44000000);
            int contentH = trackH + this.maxScrollY;
            int thumbH = Math.max(16, (trackH * trackH) / Math.max(1, contentH));
            int thumbY = CONTENT_TOP + ((trackH - thumbH) * this.scrollY) / Math.max(1, this.maxScrollY);
            context.fill(barX, thumbY, barX + 4, thumbY + thumbH, 0xFF60A5FA);
        }
    }

    private void renderFoStackRows(DrawContext context) {
        FoStackDetector detector = PerfPlusClient.getFoStack();
        List<FoStackDetector.Entry> entries = detector.getEntries();
        int contentWidth = getFoContentWidth();
        List<OrderedText> noteLines = getFoNoteLines(contentWidth);
        int noteY = getFoNoteTopY(noteLines.size());
        int pageSize = getFoPageSize(noteLines.size());
        int totalPages = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        int safePage = Math.max(0, Math.min(foPage, totalPages - 1));

        Text header = Text.translatable(
                "perfplus.fostack.header",
                detector.countLoaded(),
                entries.size(),
                safePage + 1,
                totalPages
        );
        if (this.textRenderer.getWidth(header) > contentWidth) {
            header = Text.literal(this.textRenderer.trimToWidth(header.getString(), contentWidth));
        }
        context.drawCenteredTextWithShadow(this.textRenderer, header, this.width / 2, 58, 0xFFD0E8FF);

        int start = safePage * pageSize;
        int end = Math.min(entries.size(), start + pageSize);
        int leftX = this.width / 2 - contentWidth / 2;
        int rightX = leftX + contentWidth;
        int y = 76;

        for (int i = start; i < end; i++) {
            FoStackDetector.Entry entry = entries.get(i);
            int bg = (i % 2 == 0) ? 0x55000000 : 0x33000000;
            context.fill(leftX - 4, y - 2, rightX + 4, y + 18, bg);

            String statusKey;
            int statusColor;
            if (entry.loaded()) {
                if (entry.perfplusOverlap() && draft.respectCompanionMods) {
                    statusKey = "perfplus.fostack.status.yielded";
                    statusColor = 0xFF7CE8FF;
                } else {
                    statusKey = "perfplus.fostack.status.loaded";
                    statusColor = 0xFF66FF88;
                }
            } else if (entry.perfplusOverlap()) {
                statusKey = "perfplus.fostack.status.builtin";
                statusColor = 0xFFFFD666;
            } else {
                statusKey = "perfplus.fostack.status.missing";
                statusColor = 0xFFFF8888;
            }

            Text statusText = Text.translatable(statusKey);
            int statusW = this.textRenderer.getWidth(statusText);
            context.drawTextWithShadow(this.textRenderer, statusText, rightX - statusW, y, statusColor);

            int nameMaxW = Math.max(40, contentWidth - statusW - 8);
            String trimmedName = this.textRenderer.trimToWidth(entry.name(), nameMaxW);
            context.drawTextWithShadow(this.textRenderer, Text.literal(trimmedName), leftX, y, 0xFFFFFFFF);

            String trimmedRole = this.textRenderer.trimToWidth(entry.role(), Math.max(40, contentWidth));
            context.drawTextWithShadow(this.textRenderer, Text.literal(trimmedRole), leftX, y + 9, 0xFFB0B8C0);
            y += 22;
        }

        int lineY = noteY;
        for (OrderedText line : noteLines) {
            int lw = this.textRenderer.getWidth(line);
            context.drawTextWithShadow(this.textRenderer, line, this.width / 2 - lw / 2, lineY, 0xFFBBBBBB);
            lineY += 10;
        }
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private void switchTab(Tab tab) {
        this.activeTab = tab;
        this.scrollY = 0;
        this.init();
    }

    private int getContentBottom() {
        return Math.max(CONTENT_TOP + 24, this.height - 34);
    }

    private void addScrollableWidget(ButtonWidget widget, int baseY) {
        this.scrollEntries.add(new ScrollEntry(widget, baseY));
        this.addDrawableChild(widget);
    }

    private void finishScrollContent(int contentBottomY) {
        int availableBottom = getContentBottom();
        this.maxScrollY = Math.max(0, contentBottomY + 4 - availableBottom);
    }

    private void updateScrollLayout() {
        this.scrollY = Math.max(0, Math.min(this.maxScrollY, this.scrollY));
        int bottom = getContentBottom();
        for (ScrollEntry entry : this.scrollEntries) {
            int y = entry.baseY() - this.scrollY;
            ButtonWidget btn = entry.button();
            btn.setY(y);
            boolean inView = y >= CONTENT_TOP && (y + btn.getHeight()) <= bottom;
            btn.visible = inView;
            btn.active = inView;
        }
    }

    private int getFoContentWidth() {
        return Math.max(120, Math.min(360, this.width - 32));
    }

    private List<OrderedText> getFoNoteLines(int contentWidth) {
        return this.textRenderer.wrapLines(Text.translatable("perfplus.fostack.note"), contentWidth);
    }

    private int getFoNoteTopY(int noteLineCount) {
        int navY = this.height - 54;
        return navY - 4 - noteLineCount * 10;
    }

    private int getFoPageSize() {
        int lineCount = this.textRenderer != null ? getFoNoteLines(getFoContentWidth()).size() : 2;
        return getFoPageSize(lineCount);
    }

    private int getFoPageSize(int noteLineCount) {
        int noteTopY = getFoNoteTopY(noteLineCount);
        int available = (noteTopY - 4) - 74;
        return Math.max(1, Math.min(FO_PAGE_SIZE, available / 22));
    }

    private int getFoTotalPages() {
        int count = PerfPlusClient.getFoStack().getEntries().size();
        int pageSize = getFoPageSize();
        return Math.max(1, (count + pageSize - 1) / pageSize);
    }

    private void addToggle(int x, int y, int w, int h, String key, boolean current, BoolSetter setter) {
        Text valueText = Text.translatable(current ? "perfplus.value.on" : "perfplus.value.off");
        Text label = Text.translatable(key).copy().append(": ").append(valueText);
        addScrollableWidget(ButtonWidget.builder(label, b -> {
            setter.set(!current);
            this.init();
        }).dimensions(x, y, w, h).tooltip(Tooltip.of(Text.translatable(key + ".tooltip"))).build(), y);
    }

    private void addIntCycle(int x, int y, int w, int h, String key, String valueKey, int current, int[] steps, IntSetter setter) {
        Text label = Text.translatable(key).copy().append(": ").append(Text.translatable(valueKey, current));
        addScrollableWidget(ButtonWidget.builder(label, b -> {
            setter.set(nextIntStep(current, steps));
            this.init();
        }).dimensions(x, y, w, h).tooltip(Tooltip.of(Text.translatable(key + ".tooltip"))).build(), y);
    }

    private void addDoubleCycle(int x, int y, int w, int h, String key, String valueKey, double current, double[] steps, DoubleSetter setter) {
        int display = (int) Math.round(current);
        Text label = Text.translatable(key).copy().append(": ").append(Text.translatable(valueKey, display));
        addScrollableWidget(ButtonWidget.builder(label, b -> {
            setter.set(nextDoubleStep(current, steps));
            this.init();
        }).dimensions(x, y, w, h).tooltip(Tooltip.of(Text.translatable(key + ".tooltip"))).build(), y);
    }

    private void addPercentCycle(int x, int y, int w, int h, String key, float current, FloatSetter setter) {
        int pct = Math.round(current * 100.0f);
        Text label = Text.translatable(key).copy().append(": ").append(Text.translatable("perfplus.value.percent", pct));
        addScrollableWidget(ButtonWidget.builder(label, b -> {
            setter.set(nextFloatStep(current, PERCENT_STEPS));
            this.init();
        }).dimensions(x, y, w, h).tooltip(Tooltip.of(Text.translatable(key + ".tooltip"))).build(), y);
    }

    private static int nextIntStep(int current, int[] steps) {
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] > current) {
                return steps[i];
            }
        }
        return steps[0];
    }

    private static double nextDoubleStep(double current, double[] steps) {
        for (double step : steps) {
            if (step > current + 0.001) {
                return step;
            }
        }
        return steps[0];
    }

    private static float nextFloatStep(float current, float[] steps) {
        for (float step : steps) {
            if (step > current + 0.001f) {
                return step;
            }
        }
        return steps[0];
    }

    private static void copyInto(PerfPlusConfig src, PerfPlusConfig dst) {
        dst.dynamicFpsEnabled = src.dynamicFpsEnabled;
        dst.unfocusedFpsLimit = src.unfocusedFpsLimit;
        dst.minimizedFpsLimit = src.minimizedFpsLimit;
        dst.idleMenuFpsLimit = src.idleMenuFpsLimit;
        dst.unfocusedVolumeMultiplier = src.unfocusedVolumeMultiplier;
        dst.minimizedMute = src.minimizedMute;
        dst.particleOptimizationEnabled = src.particleOptimizationEnabled;
        dst.maxParticleDistance = src.maxParticleDistance;
        dst.reduceParticlesWhenUnfocused = src.reduceParticlesWhenUnfocused;
        dst.ambientParticleRate = src.ambientParticleRate;
        dst.maxAmbientParticlesPerSecond = src.maxAmbientParticlesPerSecond;
        dst.shadowCullingEnabled = src.shadowCullingEnabled;
        dst.maxEntityShadowDistance = src.maxEntityShadowDistance;
        dst.entityLabelCullingEnabled = src.entityLabelCullingEnabled;
        dst.maxEntityLabelDistance = src.maxEntityLabelDistance;
        dst.blockEntityCullingEnabled = src.blockEntityCullingEnabled;
        dst.maxBlockEntityDistance = src.maxBlockEntityDistance;
        dst.adaptiveFrameSmoothing = src.adaptiveFrameSmoothing;
        dst.fixSpectatorBlockBreakEffects = src.fixSpectatorBlockBreakEffects;
        dst.fixLinuxChatKeyLeak = src.fixLinuxChatKeyLeak;
        dst.fixUnfocusedVolumeLeak = src.fixUnfocusedVolumeLeak;
        dst.respectCompanionMods = src.respectCompanionMods;
    }

    private record ScrollEntry(ButtonWidget button, int baseY) {
    }

    private enum Tab {
        PERFORMANCE,
        BUGFIXES,
        FO_STACK
    }

    @FunctionalInterface
    private interface BoolSetter {
        void set(boolean value);
    }

    @FunctionalInterface
    private interface IntSetter {
        void set(int value);
    }

    @FunctionalInterface
    private interface DoubleSetter {
        void set(double value);
    }

    @FunctionalInterface
    private interface FloatSetter {
        void set(float value);
    }
}
