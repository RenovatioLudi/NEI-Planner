package com.gtnhplanner.mui.utils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import com.ezylang.evalex.EvaluationException;
import com.ezylang.evalex.Expression;
import com.ezylang.evalex.config.ExpressionConfiguration;
import com.ezylang.evalex.data.DataAccessorIfc;
import com.ezylang.evalex.data.EvaluationValue;
import com.ezylang.evalex.operators.AbstractOperator;
import com.ezylang.evalex.operators.OperatorIfc;
import com.ezylang.evalex.operators.PostfixOperator;
import com.ezylang.evalex.operators.arithmetic.InfixModuloOperator;
import com.ezylang.evalex.parser.ParseException;
import com.ezylang.evalex.parser.Token;

/**
 * The number boxes' arithmetic, as ModularUI reads it: EvalEx's operators and functions (sqrt, max, round and the
 * rest), a trailing % for hundredths, and SI prefixes (1.5k, 2M, 250m; X for exa, as E is Euler's number).
 */
public final class MathUtils {

    private MathUtils() {}

    private static final ExpressionConfiguration CONFIG = ExpressionConfiguration.builder()
        .arraysAllowed(false)
        .structuresAllowed(false)
        .stripTrailingZeros(true)
        .allowOverwriteConstants(true)
        .dataAccessorSupplier(CaseSensitive::new)
        .build()
        .withAdditionalOperators(Map.entry("%", new Percent()), Map.entry("§", new InfixModuloOperator()));

    /**
     * A % with something to work on after it is the remainder. ModularUI's EvalEx tells the two apart itself; this one
     * takes every % after a number for hundredths, so the remainder gets a sign of its own first.
     */
    private static final Pattern REMAINDER = Pattern.compile("%(?=\\s*[\\p{L}\\p{N}_.(\"])");

    /** Each prefix's letter and power of ten; u is taken as µ, which few keyboards have. */
    private static final String PREFIXES = "QRYZXPTGMkmµunpfazyrq";
    private static final int[] POWERS = { 30, 27, 24, 21, 18, 15, 12, 9, 6, 3, -3, -6, -6, -9, -12, -15, -18, -21,
        -24, -27, -30 };

    public static int roundToClosestInt(final double v) {
        return safeInt(Math.round(v));
    }

    public static int safeInt(final long v) {
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v));
    }

    public static ParseResult parseExpression(final String expression, final double defaultValue) {
        if (expression == null || expression.isEmpty()) return ParseResult.success(defaultValue);
        // § is the remainder's own sign in here, not something to type.
        if (expression.indexOf('§') >= 0) return ParseResult.failure();
        try {
            final Expression e = new Expression(REMAINDER.matcher(expression)
                .replaceAll("§"), CONFIG);
            for (int i = 0; i < POWERS.length; i++)
                e.with(String.valueOf(PREFIXES.charAt(i)), Math.pow(10, POWERS[i]));
            return ParseResult.success(
                e.evaluate()
                    .getNumberValue()
                    .doubleValue());
        } catch (final EvaluationException | ParseException | RuntimeException e) {
            return ParseResult.failure();
        }
    }

    /** A name is what it was written as, so m stays milli beside M for mega. */
    private static final class CaseSensitive implements DataAccessorIfc {

        private final Map<String, EvaluationValue> values = new HashMap<>();

        @Override
        public EvaluationValue getData(final String name) {
            return values.get(name);
        }

        @Override
        public void setData(final String name, final EvaluationValue value) {
            values.put(name, value);
        }
    }

    /** 50% is 0.5; between two numbers % stays the remainder. */
    @PostfixOperator(precedence = OperatorIfc.OPERATOR_PRECEDENCE_MULTIPLICATIVE - 1)
    private static final class Percent extends AbstractOperator {

        @Override
        public EvaluationValue evaluate(final Expression expression, final Token operator,
            final EvaluationValue... operands) throws EvaluationException {
            if (!operands[0].isNumberValue()) throw EvaluationException.ofUnsupportedDataTypeInOperation(operator);
            return expression.convertValue(
                operands[0].getNumberValue()
                    .divide(
                        BigDecimal.valueOf(100),
                        expression.getConfiguration()
                            .getMathContext()));
        }
    }
}
