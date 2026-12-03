package et.tms.application.common;

import java.util.function.Function;

/**
 * Either a success value or a typed error. Sealed, so a switch over a
 * Result must handle both cases or it does not compile.
 */
public sealed interface Result<V, E> {
  record Success<V, E>(V value) implements Result<V, E> {
  }

  record Failure<V, E>(E error) implements Result<V, E> {
  }

  static <V, E> Result<V, E> success(V value) {
    return new Success<>(value);
  }

  static <V, E> Result<V, E> failure(E error) {
    return new Failure<>(error);
  }

  default <T> T match(Function<? super V, ? extends T> onSuccess,
      Function<? super E, ? extends T> onFailure) {
    return switch (this) {
      case Success<V, E> s -> onSuccess.apply(s.value());
      case Failure<V, E> f -> onFailure.apply(f.error());
    };
  }
}