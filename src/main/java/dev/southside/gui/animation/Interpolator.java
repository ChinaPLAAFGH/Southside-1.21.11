package dev.southside.gui.animation;

@FunctionalInterface
public interface Interpolator<T> {
   T interpolate(float f, T t);
}
