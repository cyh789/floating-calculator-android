package com.floatingcalculator.app;

/** Pure expression editing shared by the activity and floating calculator. */
public final class ExpressionEditor {
    private static final String[] FUNCTIONS = { "sqrt(", "sin(", "cos(", "tan(", "log(", "ln(" };

    private ExpressionEditor() { }

    /** Applies one calculator key; the caller owns result resets and length limits. */
    public static String append(String expression, String token) {
        String current = expression == null ? "" : expression;
        if (token == null || token.isEmpty()) return current;
        if (".".equals(token)) return appendDecimal(current);
        if (token.length() != 1 || !isOperator(token.charAt(0))) return current + token;

        char operator = token.charAt(0);
        int end = current.length();
        if (end == 0) return isMinus(operator) ? token : current;

        // A sign in a displayed scientific result belongs to its exponent. Keep
        // such incomplete literals editable without adding an invalid binary op.
        if (current.endsWith("E")) {
            if (isMinus(operator)) return current + "-";
            if (operator == '+') return current + "+";
            return current;
        }
        if (isExponentSign(current, end - 1)) {
            if (isMinus(operator)) return current.substring(0, end - 1) + "-";
            if (operator == '+') return current.substring(0, end - 1) + "+";
            return current;
        }

        char last = current.charAt(end - 1);
        if (isMinus(operator)) {
            // Allow one pending unary minus after an operator or opening group.
            // Repeated presses do not accumulate a chain of unary signs.
            if (isMinus(last) && isUnaryMinusAt(current, end - 1)) return current;
            return current + token;
        }
        if (last == '(') return current;
        int operatorsStart = trailingOperatorsStart(current);
        if (operatorsStart < end) {
            String prefix = current.substring(0, operatorsStart);
            if (prefix.isEmpty() || prefix.endsWith("(")) return current;
            return prefix + token;
        }
        return current + token;
    }

    /** Flips the last number, constant, or complete group without changing earlier terms. */
    public static String toggleSign(String expression) {
        String current = expression == null ? "" : expression;
        if (current.isEmpty()) return "−";
        if (current.equals("−") || current.equals("-")) return "";
        int end = current.length();
        if (isExponentSign(current, end - 1)) {
            char sign = current.charAt(end - 1);
            return current.substring(0, end - 1) + (isMinus(sign) ? "+" : "-");
        }
        if (current.endsWith("E")) return current + "-";

        char last = current.charAt(end - 1);
        if (isOperator(last) || last == '(') {
            if (isMinus(last) && isUnaryMinusAt(current, end - 1)) return current.substring(0, end - 1);
            return current + "−";
        }

        int start = operandStart(current, end);
        if (start < 0) return current;
        String prefix = current.substring(0, start);
        String operand = current.substring(start);

        // Negative wrappers are generated for groups and implicit products. Since
        // start is the matching opening bracket, only this complete group unwraps.
        if ((operand.startsWith("(−") || operand.startsWith("(-")) && operand.endsWith(")")) {
            String inner = operand.substring(2, operand.length() - 1);
            if (operandStart(inner, inner.length()) == 0) return prefix + inner;
        }
        if (start > 0 && isMinus(current.charAt(start - 1)) && isUnaryMinusAt(current, start - 1)) {
            return current.substring(0, start - 1) + operand;
        }
        boolean groupOrFunction = operand.indexOf('(') >= 0;
        boolean implicitProduct = !prefix.isEmpty() && !isOperator(prefix.charAt(prefix.length() - 1))
                && prefix.charAt(prefix.length() - 1) != '(';
        return prefix + (groupOrFunction || implicitProduct ? "(−" + operand + ")" : "−" + operand);
    }

    /** Removes a trailing function key in one press, otherwise one character. */
    public static String backspace(String expression) {
        String current = expression == null ? "" : expression;
        for (String function : FUNCTIONS) {
            int start = current.length() - function.length();
            if (start >= 0 && current.regionMatches(true, start, function, 0, function.length())) {
                return current.substring(0, start);
            }
        }
        return current.isEmpty() ? current : current.substring(0, current.length() - 1);
    }

    private static String appendDecimal(String expression) {
        int end = expression.length();
        int start = numberStart(expression, end);
        if (start >= 0) {
            String number = expression.substring(start);
            if (number.indexOf('.') >= 0 || number.indexOf('E') >= 0) return expression;
            return expression + ".";
        }
        if (expression.endsWith("E") || (end > 0 && isExponentSign(expression, end - 1))) return expression;
        return expression + "0.";
    }

    private static int operandStart(String expression, int end) {
        if (end == 0) return -1;
        char last = expression.charAt(end - 1);
        if (last == '%') return operandStart(expression, end - 1);
        if (last == ')') {
            int balance = 0;
            for (int index = end - 1; index >= 0; index--) {
                char character = expression.charAt(index);
                if (character == ')') balance++;
                else if (character == '(' && --balance == 0) {
                    for (String function : FUNCTIONS) {
                        String name = function.substring(0, function.length() - 1);
                        int functionStart = index - name.length();
                        if (functionStart >= 0 && expression.regionMatches(true, functionStart, name, 0, name.length())) {
                            return functionStart;
                        }
                    }
                    return index;
                }
            }
            return -1;
        }
        int number = numberStart(expression, end);
        if (number >= 0) return number;
        if (last == 'π' || last == 'e' || last == 'E') return end - 1;
        if (end >= 2 && expression.regionMatches(true, end - 2, "pi", 0, 2)) return end - 2;
        return -1;
    }

    /** Finds one decimal/scientific literal ending at end; excludes its unary sign. */
    private static int numberStart(String expression, int end) {
        int index = end - 1;
        if (index < 0 || (!isDigit(expression.charAt(index)) && expression.charAt(index) != '.')) return -1;
        while (index >= 0 && (isDigit(expression.charAt(index)) || expression.charAt(index) == '.')) index--;
        if (index >= 0 && isExponentSign(expression, index)) index--;
        if (index >= 0 && expression.charAt(index) == 'E') {
            index--;
            while (index >= 0 && (isDigit(expression.charAt(index)) || expression.charAt(index) == '.')) index--;
        }
        return index + 1;
    }

    private static int trailingOperatorsStart(String expression) {
        int index = expression.length() - 1;
        while (index >= 0 && isOperator(expression.charAt(index)) && !isExponentSign(expression, index)) index--;
        return index + 1;
    }

    private static boolean isUnaryMinusAt(String expression, int index) {
        if (!isMinus(expression.charAt(index)) || isExponentSign(expression, index)) return false;
        return index == 0 || isOperator(expression.charAt(index - 1)) || expression.charAt(index - 1) == '(';
    }

    private static boolean isExponentSign(String expression, int index) {
        if (index < 2 || index >= expression.length()) return false;
        char character = expression.charAt(index);
        return (character == '+' || isMinus(character)) && expression.charAt(index - 1) == 'E'
                && (isDigit(expression.charAt(index - 2)) || expression.charAt(index - 2) == '.');
    }

    private static boolean isOperator(char character) {
        return "+−-×÷*/^".indexOf(character) >= 0;
    }

    private static boolean isMinus(char character) {
        return character == '−' || character == '-';
    }

    private static boolean isDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
