package dev.southside.orbit;

public class NoLambdaFactoryException extends RuntimeException {
   public NoLambdaFactoryException(Class<?> clazz) {
      super("No registered lambda listener for '" + clazz.getName() + "'.");
   }
}
