package cc.polyfrost.oneconfig.renderer.font;

import cc.polyfrost.oneconfig.renderer.LwjglManager;

public interface FontHelper {
   FontHelper INSTANCE = LwjglManager.INSTANCE.getFontHelper();

   void loadFont(long context, Font font);

   void initialize(long context);
}
