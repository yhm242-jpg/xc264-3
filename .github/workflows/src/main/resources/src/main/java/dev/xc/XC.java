package dev.xc;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;

public class XC implements ClientModInitializer {
    public static final Map<String, Mods.Mod> MODS = new LinkedHashMap<>();

    @Override
    public void onInitializeClient() {
        Mods.register(MODS);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;
            for (Mods.Mod m : MODS.values()) if (m.on) m.tick(mc);
        });

        ClientSendMessageEvents.ALLOW_COMMAND.register(cmd -> {
            String c = cmd.trim();
            if (!(c.equals("xc") || c.startsWith("xc "))) return true;
            Minecraft mc = Minecraft.getInstance();
            String[] a = c.split("\\s+");
            if (a.length < 2 || a[1].equals("list")) {
                StringBuilder sb = new StringBuilder("XC: ");
                for (var e : MODS.entrySet()) sb.append(e.getKey()).append(e.getValue().on ? "(acik) " : " ");
                msg(mc, sb.toString());
            } else if (a[1].equals("off")) {
                for (Mods.Mod m : MODS.values()) m.set(mc, false);
                msg(mc, "XC: hepsi kapandi");
            } else {
                Mods.Mod m = MODS.get(a[1].toLowerCase());
                if (m == null) msg(mc, "XC: bilinmeyen modul. /xc list");
                else { m.set(mc, !m.on); msg(mc, "XC " + a[1] + (m.on ? " ACIK" : " KAPALI")); }
            }
            return false;
        });
    }

    static void msg(Minecraft mc, String s) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(s), false);
    }
}
