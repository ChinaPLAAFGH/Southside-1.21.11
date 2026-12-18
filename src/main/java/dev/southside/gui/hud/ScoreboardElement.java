package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import dev.southside.Southside;
import dev.southside.mixin.hud.InGameHudAccessor;
import dev.southside.module.impl.render.ScoreBoard;
import dev.southside.utils.text.NameProtectManager;
import java.lang.ref.WeakReference;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public class ScoreboardElement extends LayoutHud<ScoreboardElement.ScoreboardLayout> {
   private static final Component SCORE_SEPARATOR = Component.literal(": ");
   private static final float PADDING = 5.0F;
   private static final float HEADER_HEIGHT = 16.0F;
   private static final float ROW_HEIGHT = 9.0F;
   public final Switch noScore = new Switch("No Score", true);

   private transient ScoreboardLayout cached;
   private transient WeakReference<Objective> cachedObjective;
   private transient Font cachedFont;
   private transient Language cachedLanguage;
   private transient long cachedRules, lastRefresh;
   private transient boolean cachedScores, cachedUniform, cachedJapanese;

   public ScoreboardElement(float x, float y, float scale) {
      super(x, y, 1, scale);
   }

   private boolean isVanillaStyle() {
      ScoreBoard module = getScoreBoardModule();
      return module != null && module.style.isMode("Vanilla");
   }

   private boolean isSimpleStyle() {
      ScoreBoard module = getScoreBoardModule();
      return module != null && module.style.isMode("Simple");
   }

   private boolean isNoScore() {
      return noScore == null || noScore.getValue();
   }

   private ScoreBoard getScoreBoardModule() {
      Southside southside = Southside.INSTANCE;
      if (southside == null || southside.getModuleManager() == null) {
         return null;
      }
      return southside.getModuleManager().findModuleByClass(ScoreBoard.class);
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      ScoreboardLayout layout = layout(preview);
      if (layout == null) {
         return 0.0F;
      }
      return (layout.width() + (isVanillaStyle() ? 8.0F : 10.0F)) * scale;
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      ScoreboardLayout layout = layout(preview);
      if (layout == null) {
         return 0.0F;
      }
      return getPanelHeight(layout, isVanillaStyle()) * scale;
   }

   private static float getPanelHeight(ScoreboardLayout layout, boolean vanilla) {
      if (vanilla) {
         return Math.max((layout.lines().length + 1) * ROW_HEIGHT, ROW_HEIGHT + 4.0F);
      }
      float bodyHeight = layout.lines().length > 0
         ? layout.lines().length * ROW_HEIGHT + PADDING * 2.0F
         : ROW_HEIGHT + PADDING * 2.0F;
      return HEADER_HEIGHT + bodyHeight;
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrixStack, float x, float y, float scale, boolean preview) {
      ScoreboardLayout layout = layout(preview);
      if (layout == null) {
         return;
      }
      boolean vanilla = isVanillaStyle();
      float width = layout.width() + (vanilla ? 8.0F : PADDING * 2.0F);
      float height = getPanelHeight(layout, vanilla);
      drawBackground(context, x, y, width, height, scale, vanilla);
      drawContents(context, layout, x, y, scale, vanilla);
   }

   private void drawBackground(GuiGraphics context, float x, float y, float width, float height, float scale, boolean vanilla) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      if (vanilla || isSimpleStyle()) {
         var pose = context.pose();
         pose.pushMatrix();
         try {
            pose.translate(x, y);
            pose.scale(scale, scale);
            context.fill(0, 0, (int)width, (int)height, vanilla ? 0x50000000 : 0xB4000000);
            context.fill(0, 0, (int)width, (int)(vanilla ? ROW_HEIGHT : HEADER_HEIGHT), vanilla ? 0x60303030 : 0x20FFFFFF);
         } finally {
            pose.popMatrix();
         }
      } else {
         int backgroundColor = client.options.getBackgroundColor(0.3F);
         int headerColor = client.options.getBackgroundColor(0.4F);
         renderer.setupAndDraw(true, vg -> {
            float radius = 5.0F * scale;
            renderer.drawRoundedRect(vg, x, y, width * scale, height * scale, backgroundColor, radius);
            renderer.drawRoundedRectVaried(vg, x, y, width * scale, HEADER_HEIGHT * scale,
               headerColor, radius, radius, 0.0F, 0.0F);
         });
      }
   }

   private void drawContents(GuiGraphics context, ScoreboardLayout layout, float x, float y, float scale, boolean vanilla) {
      var matrices = context.pose();
      matrices.pushMatrix();
      matrices.translate(x, y);
      matrices.scale(scale, scale);
      int padding = vanilla ? 4 : (int) PADDING;
      int titleX = vanilla
         ? (int) ((layout.width() + 8.0F - layout.title().width()) / 2.0F)
         : (int) (padding + (layout.width() - layout.title().width()) / 2.0F);
      context.drawString(client.font, layout.title().text(), titleX, vanilla ? 1 : 5, -1, false);

      float firstRowY = vanilla ? ROW_HEIGHT : HEADER_HEIGHT + PADDING;
      ScoreboardLine[] lines = layout.lines();
      for (int index = 0; index < lines.length; index++) {
         ScoreboardLine line = lines[index];
         int rowY = (int) (firstRowY + index * ROW_HEIGHT);
         context.drawString(client.font, line.name().text(), padding, rowY, -1, false);
         drawEntryScore(context, layout, line, padding, rowY);
      }
      matrices.popMatrix();
   }

   private void drawEntryScore(GuiGraphics context, ScoreboardLayout layout, ScoreboardLine line, int x, int y) {
      if (line.score() != null && line.score().width() > 0) {
         int scoreX = x + layout.width() - line.score().width();
         context.drawString(client.font, layout.separator().text(), scoreX - layout.separator().width(), y, -1, false);
         context.drawString(client.font, line.score().text(), scoreX, y, -1, false);
      }
   }

   @Override
   protected ScoreboardLayout buildLayout(boolean preview) {
      Objective objective = getDisplayObjective();
      if (client.gui == null || (objective == null && !preview)) {
         cached = null;
         cachedObjective = null;
         return null;
      }
      Font font = ((InGameHudAccessor)client.gui).invokeGetTextRenderer();
      Language language = Language.getInstance();
      long rules = NameProtectManager.revision();
      boolean scores = !isNoScore();
      boolean uniform = client.options.forceUnicodeFont().get(), japanese = client.options.japaneseGlyphVariants().get();
      boolean same = cached != null && (objective == null ? cachedObjective == null : cachedObjective != null && cachedObjective.get() == objective)
         && cachedFont == font && cachedLanguage == language && cachedRules == rules && cachedScores == scores
         && cachedUniform == uniform && cachedJapanese == japanese;
      // Score values and team prefixes can mutate on the same objective. Refresh at most
      // once per 50 ms for those changes, even while paused; changing objectives/rules is immediate.
      long now = Util.getMillis();
      if (same && (objective == null || now - lastRefresh < 50L)) return cached;
      ScoreboardLayout previous = same ? cached : null;
      MeasuredText title = measure(objective == null ? Component.literal("Scoreboard") : objective.getDisplayName(),
         previous == null ? null : previous.title(), font);
      MeasuredText separator = scores ? measure(SCORE_SEPARATOR, previous == null ? null : previous.separator(), font) : null;
      ScoreboardLine[] lines = objective == null ? new ScoreboardLine[]{
         demoLine(font, "Player 1", "12", scores), demoLine(font, "Player 2", "7", scores), demoLine(font, "Player 3", "3", scores)
      } : createEntriesFor(objective, font, scores, previous);
      int width = title.width();
      for (ScoreboardLine line : lines) {
         int extra = line.score() != null && line.score().width() > 0 ? separator.width() + line.score().width() : 0;
         width = Math.max(width, line.name().width() + extra);
      }
      if (!same) cachedObjective = objective == null ? null : new WeakReference<>(objective);
      cachedFont = font;
      cachedLanguage = language;
      cachedRules = rules;
      cachedScores = scores;
      cachedUniform = uniform;
      cachedJapanese = japanese;
      lastRefresh = now;
      return cached = new ScoreboardLayout(title, lines, width, separator);
   }

   private Objective getDisplayObjective() {
      if (client.level == null) {
         return null;
      }
      Scoreboard scoreboard = client.level.getScoreboard();
      PlayerTeam team = client.player == null ? null : scoreboard.getPlayersTeam(client.player.getScoreboardName());
      if (team != null) {
         DisplaySlot teamSlot = DisplaySlot.teamColorToSlot(team.getColor());
         if (teamSlot != null) {
            Objective objective = scoreboard.getDisplayObjective(teamSlot);
            if (objective != null) {
               return objective;
            }
         }
      }
      return scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
   }

   private ScoreboardLine[] createEntriesFor(Objective objective, Font font, boolean scores, ScoreboardLayout previous) {
      NumberFormat format = scores ? objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT) : null;
      Scoreboard scoreboard = objective.getScoreboard();
      var entries = scoreboard.listPlayerScores(objective).stream()
         .filter(entry -> !entry.isHidden()).sorted(InGameHudAccessor.getSCOREBOARD_ENTRY_COMPARATOR()).limit(15).toList();
      ScoreboardLine[] lines = new ScoreboardLine[entries.size()];
      for (int i = 0; i < lines.length; i++) {
         PlayerScoreEntry entry = entries.get(i);
         ScoreboardLine old = previous != null && i < previous.lines().length ? previous.lines()[i] : null;
         Component name = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName());
         lines[i] = new ScoreboardLine(measure(name, old == null ? null : old.name(), font),
            scores ? measure(entry.formatValue(format), old == null ? null : old.score(), font) : null);
      }
      return lines;
   }

   private static ScoreboardLine demoLine(Font font, String name, String score, boolean scores) {
      return new ScoreboardLine(measure(Component.literal(name), null, font),
         scores ? measure(Component.literal(score), null, font) : null);
   }

   private static MeasuredText measure(Component value, MeasuredText old, Font font) {
      if (old != null && value.equals(old.source())) return old;
      // Use a fresh visual sequence on invalidation: cached chat components can retain
      // the name-protection rules they were created with. Measure exactly what we submit.
      FormattedCharSequence text = Language.getInstance().getVisualOrder(value);
      return new MeasuredText(value, text, font.width(text));
   }

   record ScoreboardLayout(MeasuredText title, ScoreboardLine[] lines, int width, MeasuredText separator) {}
   private record ScoreboardLine(MeasuredText name, MeasuredText score) {}
   private record MeasuredText(Component source, FormattedCharSequence text, int width) {}
}
