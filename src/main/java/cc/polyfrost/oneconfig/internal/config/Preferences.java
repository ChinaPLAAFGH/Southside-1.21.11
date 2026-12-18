/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.internal.config;

import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.options.WrappedValue;
import cc.polyfrost.oneconfig.config.options.impl.Button;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.KeyBind;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.utils.TickDelay;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import org.lwjgl.glfw.GLFW;

public class Preferences extends InternalConfig {
    public static Preferences INSTANCE;

    public KeyBind oneConfigKeyBind = new KeyBind(
            "Click GUI OneKeyBind", "Choose what key opens the OneConfig UI", 2,
            new OneKeyBind(GLFW.GLFW_KEY_RIGHT_SHIFT)) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Switch imeSupport = new Switch("IME Support",
            "Enable composition text and cursor-following IME candidates on Windows", 2, true) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Switch enableBlur = new Switch("Enable Blur", true) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Slider blurMaxRadius = new Slider(
            "Blur Max Radius", 1.0F, 50.0F,
            "Maximum blur radius. Higher values look stronger but cost more FPS.",
            false, 0.1F, 5.0F) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Slider blurFadeStep = new Slider(
            "Blur Fade Step", 0.01F, 2.0F,
            "Blur animation speed per frame. Higher values fade faster and are lighter on FPS.",
            false, 0.01F, 0.25F) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Slider blurSampleRate = new Slider(
            "Blur Sample Rate", 1.0F, 4.0F,
            "Reduces blur sampling density while keeping blur range. 1.0 is full quality; higher values improve FPS.",
            false, 0.1F, 1.0F) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Switch enableCustomScale = new Switch("Use custom GUI scale", false) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Switch enableCustomNotificationScale = new Switch("Use custom Notification scale", false) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Slider customScale = new Slider("Custom GUI scale", 0.5F, 2.0F, "", false, 1.0F) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Slider customNotificationScale = new Slider("Custom Notification scale", 0.5F, 2.0F, "", false, 1.0F) {
        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Dropdown openingBehavior = new Dropdown(
            "Opening Behavior", new String[]{"Mods", "Preferences", "Previous page", "Smart reset"},
            "Choose which page will show when you open OneConfig", 2, 3) {
        @Override
        public String category() {
            return "Behavior";
        }

        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Switch showPageAnimationOnOpen = new Switch(
            "Show opening page animation",
            "Whether or not to show the page switch animation when opening OneConfig", 2, false) {
        @Override
        public String category() {
            return "Behavior";
        }

        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public Slider timeUntilReset = new Slider(
            "Time before reset", 5.0F, 60.0F,
            "How much time (in seconds) before opening back to the \"Mods\" page", false, 15) {
        @Override
        public String category() {
            return "Behavior";
        }

        @Override
        public String subcategory() {
            return "GUI Settings";
        }
    };

    public cc.polyfrost.oneconfig.config.options.impl.Number searchDistance =
            new cc.polyfrost.oneconfig.config.options.impl.Number(
                    "Search Distance", 0.0F, 10.0F,
                    "The maximum Levenshtein distance to search for similar config names", 2) {
                @Override
                public String category() {
                    return "Behavior";
                }

                @Override
                public String subcategory() {
                    return "Search";
                }
            };

    public Switch guiOpenAnimation = new Switch(
            "Opening Animation", "Plays an animation when opening the GUI", true) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Global";
        }
    };

    public Switch guiClosingAnimation = new Switch(
            "Closing Animation", "Plays an animation when closing the GUI", true) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Global";
        }
    };

    public Slider animationTime = new Slider(
            "Opening Time", 0.05F, 2.0F,
            "The duration of the opening and closing animations, in seconds", false, 0.6F) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Global";
        }
    };

    public Dropdown animationType = new Dropdown(
            "Opening Type", new String[]{"Subtle", "Full"},
            "The type of opening/closing animation to use", 1, 0) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Global";
        }
    };

    public Switch showPageAnimations = new Switch(
            "Show Page Animations", "Enables or disables the page switch animation", true) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Pages";
        }
    };

    public Slider pageAnimationDuration = new Slider(
            "Page Animation Duration", 0.1F, 0.6F,
            "The duration of the page switch animation, in seconds", false, 0.3F) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Pages";
        }
    };

    public Switch toggleSwitchBounce = new Switch(
            "Toggle Switch Bounce", "Enables or disables the bounce animation on toggle switches", true) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Toggles";
        }
    };

    public Slider trackerResponseDuration = new Slider(
            "Tracker Response Time", 0.0F, 100.0F,
            "The time it takes for the slider tracker to move, in milliseconds", false, 60) {
        @Override
        public String category() {
            return "Animations";
        }

        @Override
        public String subcategory() {
            return "Sliders";
        }
    };

    public Button button = new Button(
            "Show First Launch Message", "Show", "Shows the first launch message again", 1,
            () -> {
                firstLaunch.setValue(true);
                oneconfigOpened = false;
                save();
            });

    public static WrappedValue<Boolean> firstLaunch = new WrappedValue<>("First Launch", true);
    public static transient boolean oneconfigOpened = false;

    public Preferences() {
        super("Preferences", "Preferences.json");
        INSTANCE = this;
        initialize();

        addListener(enableBlur.getLabel(), Preferences::reloadBlur);
        addListener(blurMaxRadius.getLabel(), Preferences::reloadBlur);
        addListener(blurFadeStep.getLabel(), Preferences::reloadBlur);
        addListener(blurSampleRate.getLabel(), Preferences::reloadBlur);
        registerKeyBind(oneConfigKeyBind.getValue(), () ->
                new TickDelay(() -> Platform.getGuiPlatform().setCurrentScreen(OneConfigGui.create()), 1));
        addListener(animationTime.getLabel(), () -> {
            if (INSTANCE.guiOpenAnimation.getValue()) {
                OneConfigGui.INSTANCE.isClosed = true;
            }
        });

        addDependency(blurMaxRadius.getLabel(), enableBlur.getLabel());
        addDependency(blurFadeStep.getLabel(), enableBlur.getLabel());
        addDependency(blurSampleRate.getLabel(), enableBlur.getLabel());
        addDependency(guiClosingAnimation.getLabel(), guiOpenAnimation.getLabel());
        addDependency(timeUntilReset.getLabel(), "Smart Opening Behavior", () -> openingBehavior.getValue() == 3);
        addDependency(pageAnimationDuration.getLabel(), showPageAnimations.getLabel());
        INSTANCE = this;
    }

    private static void reloadBlur() {
        BlurHandler.INSTANCE.reloadBlur(Platform.getGuiPlatform().getCurrentScreen());
    }

    public static Preferences getInstance() {
        return INSTANCE == null ? (INSTANCE = new Preferences()) : INSTANCE;
    }
}
