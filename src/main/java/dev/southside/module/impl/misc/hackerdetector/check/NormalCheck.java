package dev.southside.module.impl.misc.hackerdetector.check;

import dev.southside.module.impl.misc.hackerdetector.player.PlayerData;

public interface NormalCheck extends Check {
   void onUpdate(PlayerData hackerProfile);
}
