package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.events.AddEntityEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;

public class AntiStaff extends Module {
    private static final Set<String> STAFF_NAMES = Set.of(
            "妖猫", "Andrewkrist", "BACs", "CandyApostle", "chunyi1", "CuteXiaoYY", "Davidsun",
            "叼口仙气就飘飘", "东海林皇", "抖音_awa马原", "斗战胜佛",
            "枫萧林然", "Fia9", "Fruit_Candy", "广告君A", "呱太", "Henglie", "LamMolincen_",
            "Jay__Chou", "Kiana__24", "枕上书、塑望月", "流影只会嘤嘤嘤", "绿豆奶",
            "Magician", "mc加载", "MnamLeo_", "Kuri_Turgut", "七鹤さん", "Qiiiiiii",
            "qxtmlc99", "圣上荣耀233", "神坑之逗", "霜月月OO", "Skyfoy", "Stellarcat",
            "倘若两散不如两难", "TempMono", "无量域雪", "小匪", "小H",
            "小军君、天使之翼", "xPir4te_", "虚空", "枕上书、傲寒",
            "枕上书、雪夜", "枕上书、中二少年DL", "叕口仙气就飘飘", "咩太",
            "枕上书丶塑望月", "圣上荣光233", "小军君丶天使之翼",
            "枕上书丶傲寒", "枕上书丶雪夜", "枕上书丶中二少年DL",
            "绿豆乃SAMA", "nightbary", "体贴的炼金术雀", "StarNO1", "小妖猫",
            "妖猫的PC号", "小H修bug", "xiaotufei", "元宵", "CuteGirlQlQl", "彩笔",
            "布吉岛打工仔", "元宵的测试号", "抑郁的元宵", "元宵睡不醒",
            "抖音丶小匪", "练书法的苦力怕", "KiKiAman", "WS故", "彩笔qwq",
            "管理员-1", "管理员-2", "管理员-3", "管理员-4", "管理员-5", "管理员-6",
            "管理员-7", "管理员-8", "管理员-9", "管理员-10", "天使", "艾米丽",
            "可比不来嗯忑", "鸡你太美", "神伦子", "马哥乐", "巧克布丁",
            "三国杀", "枕上书丶塑塑月", "中二少年DL", "mengchen3884");

    public final Switch autoHub = new Switch("Auto Hub", false);
    public final cc.polyfrost.oneconfig.config.options.impl.Text hubCommand =
            new cc.polyfrost.oneconfig.config.options.impl.Text("Hub Command", "返回大厅的命令", false, false, "", 1, "/hub");

    public AntiStaff() {
        super(Category.Misc, "AntiStaff");
    }

    @EventHandler
    public void onAddEntity(AddEntityEvent event) {
        Component name = event.entity.getDisplayName();
        if (name != null && STAFF_NAMES.contains(name.getString())) {
            onStaffDetected();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getPacket() instanceof ClientboundSetPlayerTeamPacket team) {
            for (String name : team.getPlayers()) {
                if (name != null && STAFF_NAMES.contains(name)) {
                    onStaffDetected();
                }
            }
        }
    }

    private void onStaffDetected() {
        for (int repeat = 0; repeat < 3; repeat++) {
            ChatUtils.sendError(Component.literal("Staff Detected!"));
        }
        if (!autoHub.getValue() || mc.player == null) {
            return;
        }
        ClientPacketListener network = mc.getConnection();
        if (network == null) {
            return;
        }
        String command = hubCommand.getValue().trim();
        if (command.isEmpty()) {
            return;
        }
        ChatUtils.sendError(Component.literal("Auto Hub → " + command));
        if (command.startsWith("/")) {
            network.sendCommand(command.substring(1));
        } else {
            network.sendChat(command);
        }
    }
}
