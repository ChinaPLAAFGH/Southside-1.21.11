package dev.southside.event.events;

import dev.southside.event.Event;

public class MovementInputEvent extends Event {
   public boolean forward;
   public boolean backward;
   public boolean left;
   public boolean right;
   public boolean sneak;
   public boolean jump;
   public boolean sprint;
   public boolean modified;

   public MovementInputEvent(
      boolean forward, boolean backward, boolean left, boolean right,
      boolean sneak, boolean jump, boolean sprint, boolean modified
   ) {
      this.forward = forward;
      this.backward = backward;
      this.left = left;
      this.right = right;
      this.sneak = sneak;
      this.jump = jump;
      this.sprint = sprint;
      this.modified = modified;
   }

   public boolean isForward() {
      return this.forward;
   }

   public void setForward(boolean forward) {
      this.forward = forward;
   }

   public boolean isBackward() {
      return this.backward;
   }

   public void setBackward(boolean backward) {
      this.backward = backward;
   }

   public boolean isLeft() {
      return this.left;
   }

   public void setLeft(boolean left) {
      this.left = left;
   }

   public boolean isRight() {
      return this.right;
   }

   public void setRight(boolean right) {
      this.right = right;
   }

   public boolean isSneak() {
      return this.sneak;
   }

   public void setSneak(boolean sneak) {
      this.sneak = sneak;
   }

   public boolean isJump() {
      return this.jump;
   }

   public void setJump(boolean jump) {
      this.jump = jump;
   }

   public boolean isSprint() {
      return this.sprint;
   }

   public void setSprint(boolean sprint) {
      this.sprint = sprint;
   }

   public boolean isModified() {
      return this.modified;
   }

   public void setModified(boolean modified) {
      this.modified = modified;
   }
}
