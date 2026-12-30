package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards against the Linux GLFW quirk (MC-122477) where the key used to open chat
 * can immediately leak into the newly focused chat text field as a typed character.
 *
 * <p>Uses {@code require = 0} as a defensive guard because {@link CharInput} was
 * introduced in 1.21.9+ and should be verified on first Gradle/Loom compile.
 * Auto-yields when Debugify is loaded.</p>
 */
@Mixin(TextFieldWidget.class)
public abstract class TextFieldWidgetMixin {
    @Shadow
    public abstract String getText();

    @Inject(
            method = "charTyped(Lnet/minecraft/client/input/CharInput;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void perfplus$guardLinuxChatKeyLeak(CharInput input, CallbackInfoReturnable<Boolean> cir) {
        if (input == null) {
            return;
        }
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.fixLinuxChatKeyLeak || PerfPlusRuntime.shouldYieldBugfixes(cfg.respectCompanionMods)) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || !(client.currentScreen instanceof ChatScreen)) {
            return;
        }
        boolean commandMode = "/".equals(this.getText());
        if (PerfPlusRuntime.shouldSuppressInitialChatChar(true, input.codepoint(), commandMode)) {
            cir.setReturnValue(true);
        }
    }
}
