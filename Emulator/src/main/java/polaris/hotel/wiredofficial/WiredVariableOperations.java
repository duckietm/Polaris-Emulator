package polaris.hotel.wiredofficial;

import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_ABS;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_ADD;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_AND;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_ASSIGN;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_BIT_COUNT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_CLEAR_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_DIV;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_GET_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_LSHIFT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_MAX;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_MIN;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_MOD;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_MUL;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_NEXT_HIGH_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_NEXT_HIGH_BIT_EXCLUSIVE;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_NEXT_LOW_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_NEXT_LOW_BIT_EXCLUSIVE;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_NOT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_OR;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_POW;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_PREV_HIGH_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_PREV_HIGH_BIT_EXCLUSIVE;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_PREV_LOW_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_PREV_LOW_BIT_EXCLUSIVE;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_RANDOM;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_RSHIFT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_SET_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_SUB;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_TOGGLE_BIT;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue.OP_XOR;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongUnaryOperator;

/**
 * The operators of the change-variable box, for that box and for the boxes that change a variable outside it (the
 * cinematic speech completion), so both compute the same value.
 */
public final class WiredVariableOperations {
    private static final int LOWEST_BIT = 0, HIGHEST_BIT = Integer.SIZE - 1;

    private WiredVariableOperations() {}

    /** {@link #apply(int, int, Integer, LongUnaryOperator)} on a normalized operator, with a thread-local random. */
    public static int applyNormalized(int operation, int currentValue, Integer operand) {
        return apply(
                normalize(operation),
                currentValue,
                operand,
                bound -> ThreadLocalRandom.current().nextLong(bound));
    }

    /** Whether the operator takes no operand (absolute value, bitwise not, bit count). */
    public static boolean isUnary(int operation) {
        return operation == OP_ABS || operation == OP_NOT || operation == OP_BIT_COUNT;
    }

    /**
     * The value {@code operation} (an operator as {@link #normalize} leaves it) makes of {@code currentValue} with
     * {@code referenceValue}. {@code randomBelow} draws 0 to n-1 for the random operator.
     */
    public static int apply(int operation, int currentValue, Integer referenceValue, LongUnaryOperator randomBelow) {
        if (referenceValue == null && isBitOperation(operation)) return currentValue;
        return switch (operation) {
            case OP_ASSIGN -> (referenceValue != null) ? referenceValue : currentValue;
            case OP_ADD -> clamp((long) currentValue + referenceValue);
            case OP_SUB -> clamp((long) currentValue - referenceValue);
            case OP_MUL -> clamp((long) currentValue * referenceValue);
            // By 0: the int bound of the value's sign, 0 for 0 (observed on AIR WIN63-202610151745).
            case OP_DIV ->
                (referenceValue == null || referenceValue == 0)
                        ? Integer.signum(currentValue) > 0
                                ? Integer.MAX_VALUE
                                : currentValue < 0 ? Integer.MIN_VALUE : 0
                        : (currentValue / referenceValue);
            case OP_POW ->
                (referenceValue == null || referenceValue < 0)
                        ? 0
                        : clamp(Math.round(Math.pow(currentValue, referenceValue)));
            case OP_MOD ->
                (referenceValue == null || referenceValue == 0) ? 0 : (int) ((long) currentValue % referenceValue);
            // "Set minimum" is a floor and "set maximum" a ceiling, as in the official client.
            case OP_MIN -> (referenceValue != null) ? Math.max(currentValue, referenceValue) : currentValue;
            case OP_MAX -> (referenceValue != null) ? Math.min(currentValue, referenceValue) : currentValue;
            case OP_RANDOM ->
                (referenceValue == null || referenceValue <= 0)
                        ? 0
                        // 0 to n-1: the bound itself is never drawn (AIR).
                        : Math.toIntExact(randomBelow.applyAsLong(referenceValue));
            case OP_ABS -> (currentValue == Integer.MIN_VALUE) ? Integer.MAX_VALUE : Math.abs(currentValue);
            case OP_AND -> (referenceValue != null) ? (currentValue & referenceValue) : currentValue;
            case OP_OR -> (referenceValue != null) ? (currentValue | referenceValue) : currentValue;
            case OP_XOR -> (referenceValue != null) ? (currentValue ^ referenceValue) : currentValue;
            case OP_NOT -> ~currentValue;
            case OP_LSHIFT -> currentValue << shift(referenceValue);
            // A logical shift: the sign bit is not copied in, as in the official client.
            case OP_RSHIFT -> currentValue >>> shift(referenceValue);
            case OP_BIT_COUNT -> Integer.bitCount(currentValue);
            case OP_GET_BIT -> isBitPosition(referenceValue) ? ((currentValue >>> referenceValue) & 1) : 0;
            case OP_SET_BIT -> isBitPosition(referenceValue) ? (currentValue | (1 << referenceValue)) : currentValue;
            case OP_CLEAR_BIT -> isBitPosition(referenceValue) ? (currentValue & ~(1 << referenceValue)) : currentValue;
            case OP_TOGGLE_BIT -> isBitPosition(referenceValue) ? (currentValue ^ (1 << referenceValue)) : currentValue;
            case OP_NEXT_LOW_BIT -> scanBit(currentValue, referenceValue, 1, false);
            case OP_NEXT_HIGH_BIT -> scanBit(currentValue, referenceValue, 1, true);
            case OP_PREV_LOW_BIT -> scanBit(currentValue, referenceValue, -1, false);
            case OP_PREV_HIGH_BIT -> scanBit(currentValue, referenceValue, -1, true);
            case OP_NEXT_LOW_BIT_EXCLUSIVE -> scanBit(currentValue, referenceValue + 1, 1, false);
            case OP_NEXT_HIGH_BIT_EXCLUSIVE -> scanBit(currentValue, referenceValue + 1, 1, true);
            case OP_PREV_LOW_BIT_EXCLUSIVE -> scanBit(currentValue, referenceValue - 1, -1, false);
            case OP_PREV_HIGH_BIT_EXCLUSIVE -> scanBit(currentValue, referenceValue - 1, -1, true);
            default -> currentValue;
        };
    }

    private static boolean isBitOperation(int operation) {
        return operation >= OP_NEXT_LOW_BIT && operation <= OP_PREV_HIGH_BIT_EXCLUSIVE;
    }

    private static boolean isBitPosition(int position) {
        return position >= LOWEST_BIT && position <= HIGHEST_BIT;
    }

    /** Walks from {@code from} one bit at a time and answers the first position whose bit matches. */
    private static int scanBit(int value, int from, int step, boolean wantSet) {
        for (int position = from; isBitPosition(position); position += step) {
            if ((((value >>> position) & 1) == 1) == wantSet) return position;
        }
        return -1;
    }

    /** The operator as the change-variable box stores it: an official operator, anything unknown is assign. */
    public static int normalize(int value) {
        return switch (value) {
            case OP_ADD,
                    OP_SUB,
                    OP_MUL,
                    OP_DIV,
                    OP_POW,
                    OP_MOD,
                    OP_MIN,
                    OP_MAX,
                    OP_RANDOM,
                    OP_ABS,
                    OP_AND,
                    OP_OR,
                    OP_XOR,
                    OP_NOT,
                    OP_LSHIFT,
                    OP_RSHIFT,
                    OP_BIT_COUNT,
                    OP_NEXT_LOW_BIT,
                    OP_NEXT_HIGH_BIT,
                    OP_PREV_LOW_BIT,
                    OP_PREV_HIGH_BIT,
                    OP_GET_BIT,
                    OP_SET_BIT,
                    OP_CLEAR_BIT,
                    OP_TOGGLE_BIT,
                    OP_NEXT_LOW_BIT_EXCLUSIVE,
                    OP_NEXT_HIGH_BIT_EXCLUSIVE,
                    OP_PREV_LOW_BIT_EXCLUSIVE,
                    OP_PREV_HIGH_BIT_EXCLUSIVE -> value;
            default -> OP_ASSIGN;
        };
    }

    private static int shift(Integer value) {
        return (value == null) ? 0 : Math.max(0, Math.min(31, value));
    }

    private static int clamp(long value) {
        return (value > Integer.MAX_VALUE)
                ? Integer.MAX_VALUE
                : ((value < Integer.MIN_VALUE) ? Integer.MIN_VALUE : (int) value);
    }
}
