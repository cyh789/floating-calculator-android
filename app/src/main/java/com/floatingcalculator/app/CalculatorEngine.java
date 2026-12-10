package com.floatingcalculator.app;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/** A bounded, Android-independent expression evaluator. */
public final class CalculatorEngine {
    private static final MathContext MATH = new MathContext(34, RoundingMode.HALF_EVEN);
    private static final MathContext DISPLAY = new MathContext(16, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal FULL_CIRCLE = new BigDecimal("360");
    private static final BigDecimal MAX_VALUE = new BigDecimal("1E308");
    private static final BigDecimal MIN_VALUE = new BigDecimal("1E-308");
    private static final int MAX_LENGTH = 512;
    private static final int MAX_DEPTH = 64;
    private static final int MAX_STEPS = 256;

    private CalculatorEngine() { }

    /**
     * Evaluates an expression. Basic arithmetic uses decimal arithmetic; scientific
     * functions use finite doubles. The result is rounded to 16 significant digits.
     *
     * Percent is postfix division by 100. A percent value used directly on the right
     * of + or - is relative to the current left value: 200+10%=220, 200-10%=180.
     * Multiplication/division/powers/functions consume the percent as its ratio:
     * 200*10%=20, 200+10%*2=200.2. Unary signs and parentheses preserve a direct
     * percent, so 200+(-10%)=180 and 200+(5+5)%=220. Chained additions apply in order.
     */
    public static String evaluate(String expression, boolean degrees) throws CalculationException {
        if (expression == null || expression.trim().isEmpty()) {
            throw new CalculationException("계산식을 입력해 주세요.");
        }
        if (expression.length() > MAX_LENGTH) {
            throw new CalculationException("계산식이 너무 깁니다.");
        }
        try {
            Parser parser = new Parser(expression, degrees);
            Value result = parser.parseExpression();
            parser.skipWhitespace();
            if (!parser.atEnd()) {
                throw new CalculationException("계산식의 기호나 괄호를 확인해 주세요.");
            }
            return format(result.number);
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new CalculationException("계산 가능한 숫자의 범위를 벗어났습니다.");
        }
    }

    /** Returns no preview until the expression is complete and valid. */
    public static String preview(String expression, boolean degrees) {
        try {
            return evaluate(expression, degrees);
        } catch (CalculationException ignored) {
            return "";
        }
    }

    private static String format(BigDecimal value) {
        if (value.signum() == 0) {
            return "0";
        }
        BigDecimal rounded = value.round(DISPLAY).stripTrailingZeros();
        int exponent = rounded.precision() - rounded.scale() - 1;
        return exponent >= -8 && exponent <= 15 ? rounded.toPlainString() : rounded.toString();
    }

    public static final class CalculationException extends Exception {
        public CalculationException(String message) {
            super(message);
        }
    }

    private static final class Value {
        final BigDecimal number;
        final boolean relativePercent;

        Value(BigDecimal number, boolean relativePercent) throws CalculationException {
            BigDecimal magnitude = number.abs();
            if (magnitude.compareTo(MAX_VALUE) > 0
                    || (number.signum() != 0 && magnitude.compareTo(MIN_VALUE) < 0)) {
                throw new CalculationException("계산 가능한 숫자의 범위를 벗어났습니다.");
            }
            this.number = number;
            this.relativePercent = relativePercent;
        }
    }

    private static final class Parser {
        private final String input;
        private final boolean degrees;
        private int position;
        private int depth;
        private int steps;

        Parser(String input, boolean degrees) {
            this.input = input;
            this.degrees = degrees;
        }

        Value parseExpression() throws CalculationException {
            Value left = parseProduct();
            while (true) {
                skipWhitespace();
                if (take('+')) {
                    Value right = parseProduct();
                    BigDecimal amount = right.relativePercent
                            ? left.number.multiply(right.number, MATH) : right.number;
                    left = value(left.number.add(amount, MATH));
                } else if (take('-') || take('−')) {
                    Value right = parseProduct();
                    BigDecimal amount = right.relativePercent
                            ? left.number.multiply(right.number, MATH) : right.number;
                    left = value(left.number.subtract(amount, MATH));
                } else {
                    return left;
                }
                step();
            }
        }

        private Value parseProduct() throws CalculationException {
            Value left = parseUnary();
            while (true) {
                int previousPosition = position;
                skipWhitespace();
                if (take('*') || take('×')) {
                    left = value(left.number.multiply(parseUnary().number, MATH));
                } else if (take('/') || take('÷')) {
                    BigDecimal divisor = parseUnary().number;
                    requireNonZero(divisor);
                    left = value(left.number.divide(divisor, MATH));
                } else if (startsImplicitFactor(previousPosition)) {
                    left = value(left.number.multiply(parseUnary().number, MATH));
                } else {
                    return left;
                }
                step();
            }
        }

        // Unary signs bind less tightly than power, while a power accepts a signed
        // exponent. This gives -2^2=-4, 2^-2=0.25, and right-associative 2^3^2=512.
        private Value parseUnary() throws CalculationException {
            if (++depth > MAX_DEPTH) {
                throw new CalculationException("괄호나 연산이 너무 복잡합니다.");
            }
            try {
                skipWhitespace();
                if (take('+')) {
                    step();
                    return parseUnary();
                }
                if (take('-') || take('−')) {
                    step();
                    Value operand = parseUnary();
                    return new Value(operand.number.negate(), operand.relativePercent);
                }
                return parsePower();
            } finally {
                depth--;
            }
        }

        private Value parsePower() throws CalculationException {
            Value base = parsePostfix();
            skipWhitespace();
            if (take('^')) {
                step();
                return power(base.number, parseUnary().number);
            }
            return base;
        }

        private Value parsePostfix() throws CalculationException {
            Value result = parsePrimary();
            skipWhitespace();
            while (take('%')) {
                step();
                result = new Value(result.number.divide(HUNDRED, MATH), true);
                skipWhitespace();
            }
            return result;
        }

        private Value parsePrimary() throws CalculationException {
            step();
            skipWhitespace();
            if (atEnd()) {
                throw new CalculationException("계산식을 완성해 주세요.");
            }
            if (take('(')) {
                Value inner = parseExpression();
                skipWhitespace();
                if (!take(')')) {
                    throw new CalculationException("닫는 괄호가 필요합니다.");
                }
                return inner;
            }
            if (take('π')) {
                return fromDouble(Math.PI);
            }
            char current = input.charAt(position);
            if (isDigit(current) || current == '.') {
                return readNumber();
            }
            if (Character.isLetter(current)) {
                return readNamedValue();
            }
            throw new CalculationException("계산식의 기호나 괄호를 확인해 주세요.");
        }

        private Value readNumber() throws CalculationException {
            int start = position;
            boolean hasDigit = false;
            while (!atEnd() && isDigit(input.charAt(position))) {
                position++;
                hasDigit = true;
            }
            if (!atEnd() && input.charAt(position) == '.') {
                position++;
                while (!atEnd() && isDigit(input.charAt(position))) {
                    position++;
                    hasDigit = true;
                }
            }
            if (!hasDigit) {
                throw new CalculationException("숫자를 확인해 주세요.");
            }
            // Output uses uppercase E for scientific notation. Lowercase e is
            // always Euler's constant, so calculator input 2e+3 means 2*e+3.
            if (!atEnd() && input.charAt(position) == 'E') {
                int scan = position + 1;
                if (scan < input.length() && (input.charAt(scan) == '+' || input.charAt(scan) == '-')) {
                    scan++;
                }
                int exponentDigits = scan;
                while (scan < input.length() && isDigit(input.charAt(scan))) {
                    scan++;
                }
                if (scan > exponentDigits) {
                    position = scan;
                } else {
                    throw new CalculationException("지수를 완성해 주세요.");
                }
            }
            if (position - start > 80) {
                throw new CalculationException("숫자가 너무 깁니다.");
            }
            return value(new BigDecimal(input.substring(start, position), MATH));
        }

        private Value readNamedValue() throws CalculationException {
            // Constants are individual tokens, including when entered adjacent to
            // another constant or a function (ee, eπ, ecos(60), pipi).
            if (input.regionMatches(true, position, "pi", 0, 2)) {
                position += 2;
                return fromDouble(Math.PI);
            }
            if (input.charAt(position) == 'e' || input.charAt(position) == 'E') {
                position++;
                return fromDouble(Math.E);
            }
            int start = position;
            while (!atEnd() && Character.isLetter(input.charAt(position))) {
                position++;
            }
            String name = input.substring(start, position).toLowerCase(Locale.ROOT);
            if (name.equals("e")) {
                return fromDouble(Math.E);
            }
            if (name.equals("pi")) {
                return fromDouble(Math.PI);
            }
            if (!name.equals("sqrt") && !name.equals("sin") && !name.equals("cos")
                    && !name.equals("tan") && !name.equals("log") && !name.equals("ln")) {
                throw new CalculationException("지원하지 않는 함수입니다.");
            }
            skipWhitespace();
            if (!take('(')) {
                throw new CalculationException("함수 뒤에 괄호를 입력해 주세요.");
            }
            Value argument = parseExpression();
            skipWhitespace();
            if (!take(')')) {
                throw new CalculationException("닫는 괄호가 필요합니다.");
            }
            return function(name, argument.number);
        }

        private Value function(String name, BigDecimal argument) throws CalculationException {
            double number = argument.doubleValue();
            if (name.equals("sqrt")) {
                if (argument.signum() < 0) {
                    throw new CalculationException("음수의 제곱근은 계산할 수 없습니다.");
                }
                return fromDouble(Math.sqrt(number));
            }
            if (name.equals("log") || name.equals("ln")) {
                if (argument.signum() <= 0) {
                    throw new CalculationException("로그에는 0보다 큰 숫자를 입력해 주세요.");
                }
                return fromDouble(name.equals("log") ? Math.log10(number) : Math.log(number));
            }
            // Reduce decimal degrees before converting to double, preserving the
            // phase of large exact angles such as 360000000000000000000090°.
            double radians = degrees ? Math.toRadians(argument.remainder(FULL_CIRCLE).doubleValue()) : number;
            if (name.equals("tan")) {
                if (Math.abs(Math.cos(radians)) < 2E-16) {
                    throw new CalculationException("이 각도의 탄젠트는 계산할 수 없습니다.");
                }
                return fromDouble(cleanTrig(Math.tan(radians), radians));
            }
            return fromDouble(cleanTrig(name.equals("sin") ? Math.sin(radians) : Math.cos(radians), radians));
        }

        private Value power(BigDecimal base, BigDecimal exponent) throws CalculationException {
            if (base.signum() == 0 && exponent.signum() < 0) {
                requireNonZero(base);
            }
            BigDecimal integerExponent = exponent.stripTrailingZeros();
            if (integerExponent.scale() <= 0 && integerExponent.abs().compareTo(new BigDecimal("1000")) <= 0) {
                int count = integerExponent.intValueExact();
                BigDecimal result = base.pow(Math.abs(count), MATH);
                return value(count < 0 ? BigDecimal.ONE.divide(result, MATH) : result);
            }
            if (base.signum() < 0 && integerExponent.scale() > 0) {
                throw new CalculationException("음수의 소수 거듭제곱은 계산할 수 없습니다.");
            }
            double result = Math.pow(base.abs().doubleValue(), exponent.doubleValue());
            if (result == 0.0 && base.signum() != 0) {
                throw new CalculationException("계산 가능한 숫자의 범위를 벗어났습니다.");
            }
            if (base.signum() < 0 && integerExponent.remainder(new BigDecimal("2")).signum() != 0) {
                result = -result;
            }
            return fromDouble(result);
        }

        private boolean startsImplicitFactor(int previousPosition) {
            if (atEnd()) {
                return false;
            }
            char next = input.charAt(position);
            if (next == '(' || next == 'π' || Character.isLetter(next)) {
                return true;
            }
            if (isDigit(next) || next == '.') {
                int previous = previousPosition - 1;
                while (previous >= 0 && Character.isWhitespace(input.charAt(previous))) {
                    previous--;
                }
                return previous >= 0 && (input.charAt(previous) == ')' || input.charAt(previous) == 'π'
                        || input.charAt(previous) == '%' || Character.isLetter(input.charAt(previous)));
            }
            return false;
        }

        private Value value(BigDecimal number) throws CalculationException {
            return new Value(number, false);
        }

        private Value fromDouble(double number) throws CalculationException {
            if (Double.isNaN(number) || Double.isInfinite(number)) {
                throw new CalculationException("계산 가능한 숫자의 범위를 벗어났습니다.");
            }
            return value(BigDecimal.valueOf(number));
        }

        private void requireNonZero(BigDecimal number) throws CalculationException {
            if (number.signum() == 0) {
                throw new CalculationException("0으로 나눌 수 없습니다.");
            }
        }

        private void step() throws CalculationException {
            if (++steps > MAX_STEPS) {
                throw new CalculationException("연산이 너무 많습니다.");
            }
        }

        private boolean take(char expected) {
            if (!atEnd() && input.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (!atEnd() && Character.isWhitespace(input.charAt(position))) {
                position++;
            }
        }

        private boolean atEnd() {
            return position >= input.length();
        }

        private static boolean isDigit(char character) {
            return character >= '0' && character <= '9';
        }

        private static double cleanTrig(double number, double radians) {
            // Remove familiar-angle roundoff while preserving tiny input angles.
            if (Math.abs(number) < 1E-15 && Math.abs(radians) > 1E-12) {
                return 0.0;
            }
            if (Math.abs(number - 1.0) < 1E-15) {
                return 1.0;
            }
            if (Math.abs(number + 1.0) < 1E-15) {
                return -1.0;
            }
            return BigDecimal.valueOf(number).round(new MathContext(15, RoundingMode.HALF_EVEN)).doubleValue();
        }
    }
}
