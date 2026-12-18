package cc.polyfrost.oneconfig.internal.renderer;

import cc.polyfrost.oneconfig.renderer.LwjglManager;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.TinyFD;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.font.FontHelper;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class LwjglManagerImpl implements LwjglManager {
   public static final Logger logger = LogManager.getLogger("OneConfig LWJGL Manager");
   public static final boolean IS_POJAV = isPojav();
   private NanoVGHelper nanoVGHelper;
   private ScissorHelper scissorHelper;
   private AssetHelper assetHelper;
   private FontHelper fontHelper;
   private TinyFD tinyFD;

   public LwjglManagerImpl() {
      try {
         nanoVGHelper = new NanoVGHelperImpl();
         scissorHelper = new ScissorHelperImpl();
         assetHelper = new AssetHelperImpl();
         fontHelper = new FontHelperImpl();
         tinyFD = new TinyFDImpl();
      } catch (Exception exception) {
         exception.printStackTrace();
      }
   }

   @Override
   public NanoVGHelper getNanoVGHelper() {
      return nanoVGHelper;
   }

   @Override
   public ScissorHelper getScissorHelper() {
      return scissorHelper;
   }

   @Override
   public AssetHelper getAssetHelper() {
      return assetHelper;
   }

   @Override
   public FontHelper getFontHelper() {
      return fontHelper;
   }

   @Override
   public TinyFD getTinyFD() {
      return tinyFD;
   }

   public static boolean isPojav() {
      try {
         Class.forName("org.lwjgl.glfw.CallbackBridge");
         logger.warn("Pojav detected, letting Pojav handle LWJGL.");
         return true;
      } catch (ClassNotFoundException exception) {
         return false;
      }
   }
}
