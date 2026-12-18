package dev.southside.utils.entity;

import net.minecraft.world.entity.LivingEntity;

public class EntityRenderSnapshot {
   public LivingEntity entity;
   public float value1;
   public float value2;
   public float value3;
   public float value4;
   public float value5;
   public float value6;

   public EntityRenderSnapshot(LivingEntity entity, float value1, float value2, float value3, float value4, float value5, float value6) {
      this.entity = entity;
      this.value1 = value1;
      this.value2 = value2;
      this.value3 = value3;
      this.value4 = value4;
      this.value5 = value5;
      this.value6 = value6;
   }

   public LivingEntity getEntity() {
      return this.entity;
   }

   public void setEntity(LivingEntity entity) {
      this.entity = entity;
   }

   public float getValue1() {
      return this.value1;
   }

   public void setValue1(float value1) {
      this.value1 = value1;
   }

   public float getValue2() {
      return this.value2;
   }

   public void setValue2(float value2) {
      this.value2 = value2;
   }

   public float getValue3() {
      return this.value3;
   }

   public void setValue3(float value3) {
      this.value3 = value3;
   }

   public float getValue4() {
      return this.value4;
   }

   public void setValue4(float value4) {
      this.value4 = value4;
   }

   public float getValue5() {
      return this.value5;
   }

   public void setValue5(float value5) {
      this.value5 = value5;
   }

   public float getValue6() {
      return this.value6;
   }

   public void setValue6(float value6) {
      this.value6 = value6;
   }
}
