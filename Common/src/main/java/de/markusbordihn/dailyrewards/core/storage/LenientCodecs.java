/*
 * Copyright 2026 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.dailyrewards.core.storage;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import com.mojang.serialization.codecs.PrimitiveCodec;
import de.markusbordihn.dailyrewards.Constants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

// DFU 6.0.8 OptionalFieldCodec#decode drops partial results, one bad element empties the field.
public class LenientCodecs {

  public static final Codec<String> TEXT =
      new PrimitiveCodec<>() {
        @Override
        public <T> DataResult<String> read(DynamicOps<T> ops, T input) {
          DataResult<String> text = ops.getStringValue(input);
          return text.result().isPresent() ? text : ops.getNumberValue(input).map(String::valueOf);
        }

        @Override
        public <T> T write(DynamicOps<T> ops, String value) {
          return ops.createString(value);
        }
      };

  public static final Codec<Boolean> FLAG =
      new PrimitiveCodec<>() {
        @Override
        public <T> DataResult<Boolean> read(DynamicOps<T> ops, T input) {
          DataResult<Boolean> flag = ops.getBooleanValue(input);
          if (flag.result().isPresent()) {
            return flag;
          }

          Optional<Boolean> parsed =
              ops.getStringValue(input).result().flatMap(LenientText::parseBoolean);
          return parsed
              .map(DataResult::success)
              .orElseGet(() -> DataResult.error(() -> input + ", use true or false."));
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Boolean value) {
          return ops.createBoolean(value);
        }
      };

  public static final Codec<Integer> NUMBER =
      new PrimitiveCodec<>() {
        @Override
        public <T> DataResult<Integer> read(DynamicOps<T> ops, T input) {
          DataResult<Number> number = ops.getNumberValue(input);
          if (number.result().isPresent()) {
            return number.map(Number::intValue);
          }

          OptionalInt parsed =
              ops.getStringValue(input)
                  .result()
                  .map(LenientText::parseInt)
                  .orElse(OptionalInt.empty());
          return parsed.isPresent()
              ? DataResult.success(parsed.getAsInt())
              : DataResult.error(() -> input + ", use a whole number.");
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Integer value) {
          return ops.createInt(value);
        }
      };

  public static final Codec<List<String>> TEXT_LIST =
      listOrEmpty(TEXT)
          .xmap(
              texts -> texts.stream().filter(text -> !text.isBlank()).map(String::trim).toList(),
              texts -> texts);

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String INVALID_VALUE = "Invalid value for ";

  private LenientCodecs() {}

  public static <K, V> Codec<Map<K, V>> map(Codec<K> keyCodec, Codec<V> valueCodec) {
    return Codec.unboundedMap(keyCodec, valueCodec).promotePartial(LenientCodecs::warnSkipped);
  }

  public static <A> Codec<List<A>> list(Codec<A> elementCodec) {
    return elementCodec.listOf().promotePartial(LenientCodecs::warnSkipped);
  }

  public static void warnInvalid(String problem) {
    log.warn("Invalid stored data: {}", problem);
  }

  public static <A> Codec<A> json(
      BiFunction<JsonElement, Consumer<String>, A> reader, Function<A, JsonElement> writer) {
    return Codec.PASSTHROUGH.comapFlatMap(
        dynamic -> {
          List<String> problems = new ArrayList<>();
          try {
            A value = reader.apply(dynamic.convert(JsonOps.INSTANCE).getValue(), problems::add);
            return problems.isEmpty()
                ? DataResult.success(value)
                : DataResult.error(() -> String.join(" ", problems), value);
          } catch (RuntimeException exception) {
            return DataResult.error(exception::getMessage);
          }
        },
        value -> new Dynamic<>(JsonOps.INSTANCE, writer.apply(value)));
  }

  public static <A> MapCodec<Optional<A>> strictOptionalField(String name, Codec<A> codec) {
    return new MapCodec<>() {
      @Override
      public <T> Stream<T> keys(DynamicOps<T> ops) {
        return Stream.of(ops.createString(name));
      }

      @Override
      public <T> DataResult<Optional<A>> decode(DynamicOps<T> ops, MapLike<T> input) {
        T value = input.get(name);
        return value == null
            ? DataResult.success(Optional.empty())
            : codec
                .parse(ops, value)
                .map(Optional::of)
                .mapError(error -> withFieldName(name, error));
      }

      @Override
      public <T> RecordBuilder<T> encode(
          Optional<A> input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        return input.isPresent() ? prefix.add(name, codec.encodeStart(ops, input.get())) : prefix;
      }
    };
  }

  public static <A> MapCodec<A> strictOptionalField(String name, Codec<A> codec, A defaultValue) {
    return strictOptionalField(name, codec)
        .xmap(
            value -> value.orElse(defaultValue),
            value -> Objects.equals(value, defaultValue) ? Optional.empty() : Optional.of(value));
  }

  public static <A> Codec<List<A>> listOrEmpty(Codec<A> elementCodec) {
    return ifShape(elementCodec.listOf(), Shape.LIST, List.of());
  }

  public static <A> Codec<A> mapOrDefault(Codec<A> codec, A defaultValue) {
    return ifShape(codec, Shape.MAP, defaultValue);
  }

  public static <K, V> MapCodec<V> dispatch(
      MapCodec<K> keyCodec, Function<V, K> key, Function<K, MapCodec<V>> valueCodec) {
    return new MapCodec<>() {
      @Override
      public <T> Stream<T> keys(DynamicOps<T> ops) {
        return keyCodec.keys(ops);
      }

      @Override
      public <T> DataResult<V> decode(DynamicOps<T> ops, MapLike<T> input) {
        return keyCodec
            .decode(ops, input)
            .flatMap(keyValue -> valueCodec.apply(keyValue).decode(ops, input));
      }

      @Override
      public <T> RecordBuilder<T> encode(V input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        K keyValue = key.apply(input);
        return valueCodec
            .apply(keyValue)
            .encode(input, ops, keyCodec.encode(keyValue, ops, prefix));
      }
    };
  }

  // DFU 6.0.8 RecordCodecBuilder writes groups of more than four fields in a shuffled order.
  public static <A> MapCodec<A> inFieldOrder(MapCodec<A> codec) {
    return new MapCodec<>() {
      @Override
      public <T> Stream<T> keys(DynamicOps<T> ops) {
        return codec.keys(ops);
      }

      @Override
      public <T> DataResult<A> decode(DynamicOps<T> ops, MapLike<T> input) {
        return codec.decode(ops, input);
      }

      @Override
      public <T> RecordBuilder<T> encode(A input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        DataResult<MapLike<T>> fields =
            codec.encode(input, ops, ops.mapBuilder()).build(ops.empty()).flatMap(ops::getMap);
        if (fields.result().isEmpty()) {
          return prefix.withErrorsFrom(fields);
        }

        MapLike<T> fieldValues = fields.result().get();
        codec
            .keys(ops)
            .distinct()
            .forEach(
                key -> {
                  T value = fieldValues.get(key);
                  if (value != null) {
                    prefix.add(key, value);
                  }
                });
        return prefix;
      }
    };
  }

  private static <A> Codec<A> ifShape(Codec<A> codec, Shape shape, A defaultValue) {
    return new Codec<>() {
      @Override
      public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
        boolean matches =
            shape == Shape.LIST
                ? ops.getStream(input).result().isPresent()
                : ops.getMap(input).result().isPresent();
        return matches
            ? codec.decode(ops, input)
            : DataResult.success(Pair.of(defaultValue, input));
      }

      @Override
      public <T> DataResult<T> encode(A input, DynamicOps<T> ops, T prefix) {
        return codec.encode(input, ops, prefix);
      }
    };
  }

  private static String withFieldName(String name, String error) {
    return error.startsWith(INVALID_VALUE)
        ? INVALID_VALUE + name + "." + error.substring(INVALID_VALUE.length())
        : INVALID_VALUE + name + ": " + error;
  }

  private static void warnSkipped(String error) {
    log.warn("Skipped invalid stored entries: {}", error);
  }

  private enum Shape {
    LIST,
    MAP
  }
}
