package com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion.gametest;

import java.util.function.Consumer;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.system.MemoryUtil;

/**
 * Mouse, wheel, key and text events pushed into SDL's own queue, so the game polls, translates and routes them exactly
 * as it does for a person. Coordinates are GUI pixels. Every method must run on the client thread.
 */
final class SmokeInput {
    static final int LEFT = 1;
    static final int RIGHT = 3;
    static final int BACKSPACE = 42;
    static final int PAGE_UP = 75;
    static final int PAGE_DOWN = 78;
    static final int ESCAPE = 41;
    private static final short LEFT_SHIFT = 1;

    private SmokeInput() {
    }

    static void press(double x, double y, int button, boolean shift) {
        SDLKeyboard.SDL_SetModState(shift ? LEFT_SHIFT : 0);
        move(x, y);
        button(x, y, button, true);
    }

    static void release(double x, double y, int button) {
        button(x, y, button, false);
        SDLKeyboard.SDL_SetModState((short) 0);
    }

    static void move(double x, double y) {
        push(event -> event.motion().type(SDLEvents.SDL_EVENT_MOUSE_MOTION).windowID(windowId()).x(windowX(x)).y(windowY(y)));
    }

    static void wheel(float amount) {
        push(event -> event.wheel().type(SDLEvents.SDL_EVENT_MOUSE_WHEEL).windowID(windowId()).y(amount));
    }

    /** Like a keyboard, sends both the position of the key and its meaning; text boxes only read the second one. */
    static void key(int scancode) {
        int keycode = SDLKeyboard.SDL_GetKeyFromScancode(scancode, (short) 0, true);
        for (boolean down : new boolean[] {true, false}) push(event -> event.key()
                .type(down ? SDLEvents.SDL_EVENT_KEY_DOWN : SDLEvents.SDL_EVENT_KEY_UP).windowID(windowId()).scancode(scancode).key(keycode).down(down));
    }

    /** The queue keeps only the pointer; these few bytes live until the game closes. */
    static void text(String value) {
        var bytes = MemoryUtil.memUTF8(value);
        push(event -> event.text().type(SDLEvents.SDL_EVENT_TEXT_INPUT).windowID(windowId()).text(bytes));
    }

    /** SDL only delivers typed text while this is on; it is what tells the operating system that a field has focus. */
    static boolean textInputActive() {
        return SDLKeyboard.SDL_TextInputActive(window().handle());
    }

    private static void button(double x, double y, int button, boolean down) {
        push(event -> event.button().type(down ? SDLEvents.SDL_EVENT_MOUSE_BUTTON_DOWN : SDLEvents.SDL_EVENT_MOUSE_BUTTON_UP)
                .windowID(windowId()).button((byte) button).down(down).clicks((byte) 1).x(windowX(x)).y(windowY(y)));
    }

    private static void push(Consumer<SDL_Event> fill) {
        try (SDL_Event event = SDL_Event.calloc()) {
            fill.accept(event);
            if (!SDLEvents.SDL_PushEvent(event)) throw new IllegalStateException("SDL refused the event");
        }
    }

    private static Window window() {
        return Minecraft.getInstance().getWindow();
    }

    private static int windowId() {
        return SDLVideo.SDL_GetWindowID(window().handle());
    }

    private static float windowX(double x) {
        return (float) (x * window().getScreenWidth() / window().getGuiScaledWidth());
    }

    private static float windowY(double y) {
        return (float) (y * window().getScreenHeight() / window().getGuiScaledHeight());
    }
}
