package dev.southside.utils.player;

import dev.southside.event.events.MovementInputEvent;
import net.minecraft.client.player.ClientInput;

public class PlayerInputState {
   public boolean forward;
   public boolean backward;
   public boolean left;
   public boolean right;
   public boolean sneak;
   public boolean jump;

   public boolean isLeft() {
      return this.left;
   }

   public static PlayerInputState fromKeyboardEvent(MovementInputEvent event) {
      return new PlayerInputState(event.isForward(), event.isBackward(), event.isLeft(), event.isRight(), event.isSneak(), event.isJump());
   }

   public boolean isJump() {
      return this.jump;
   }

   public void setForward(boolean forward) {
      this.forward = forward;
   }

   public void setBackward(boolean backward) {
      this.backward = backward;
   }

   public boolean isSneak() {
      return this.sneak;
   }

   public void setSneak(boolean sneak) {
      this.sneak = sneak;
   }

   public void setRight(boolean right) {
      this.right = right;
   }

   public boolean isBackward() {
      return this.backward;
   }

   public void setLeft(boolean left) {
      this.left = left;
   }

   public boolean isRight() {
      return this.right;
   }

   public static PlayerInputState fromInput(ClientInput input) {
      return new PlayerInputState(
         input.keyPresses.forward(),
         input.keyPresses.backward(),
         input.keyPresses.left(),
         input.keyPresses.right(),
         input.keyPresses.shift(),
         input.keyPresses.jump()
      );
   }

   public boolean isForward() {
      return this.forward;
   }

   public PlayerInputState(boolean forward, boolean backward, boolean left, boolean right, boolean sneak, boolean jump) {
      this.forward = forward;
      this.backward = backward;
      this.left = left;
      this.right = right;
      this.sneak = sneak;
      this.jump = jump;
   }

   public void setJump(boolean jump) {
      this.jump = jump;
   }
}
