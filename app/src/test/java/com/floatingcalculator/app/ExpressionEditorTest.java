package com.floatingcalculator.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ExpressionEditorTest {
    @Test
    public void operatorsReplacePendingChainsAndKeepValidUnaryMinus() {
        assertEquals("2×", ExpressionEditor.append("2×−", "×"));
        assertEquals("2+", ExpressionEditor.append("2−−", "+"));
        assertEquals("2×−", ExpressionEditor.append("2×", "−"));
        assertEquals("2−−", ExpressionEditor.append("2−", "−"));
        assertEquals("2×−", ExpressionEditor.append("2×−", "−"));
        assertEquals("", ExpressionEditor.append("", "×"));
        assertEquals("−", ExpressionEditor.append("−", "×"));
        assertEquals("(", ExpressionEditor.append("(", "÷"));
        assertEquals("(−", ExpressionEditor.append("(", "−"));
        assertEquals("2^", ExpressionEditor.append("2+", "^"));
    }

    @Test
    public void signChangesLastOperandAndCyclesPendingMinus() throws Exception {
        assertEquals("−", ExpressionEditor.toggleSign(""));
        assertEquals("", ExpressionEditor.toggleSign("−"));
        assertEquals("2+−3", ExpressionEditor.toggleSign("2+3"));
        assertEquals("-1", calculate(ExpressionEditor.toggleSign("2+3")));
        assertEquals("2+3", ExpressionEditor.toggleSign("2+−3"));
        assertEquals("2×−", ExpressionEditor.toggleSign("2×"));
        assertEquals("2×", ExpressionEditor.toggleSign("2×−"));
        assertEquals("2−−", ExpressionEditor.toggleSign("2−"));
        assertEquals("2−", ExpressionEditor.toggleSign("2−−"));
        assertEquals("(−", ExpressionEditor.toggleSign("("));
        assertEquals("(", ExpressionEditor.toggleSign("(−"));
        assertEquals("3", ExpressionEditor.toggleSign("-3"));
    }

    @Test
    public void signsOnGroupsAndFunctionsPreserveEarlierTermsAndRoundTrip() throws Exception {
        String[] expressions = { "(2+3)", "2+(3+4)", "−(2)+(3)", "sin(30)", "2+sqrt(9)", "2(3+4)", "2sin(30)", "(2)3", "2π", "πe", "200+10%" };
        for (String expression : expressions) {
            assertEquals(expression, expression, ExpressionEditor.toggleSign(ExpressionEditor.toggleSign(expression)));
        }
        assertEquals("-5", calculate(ExpressionEditor.toggleSign("−(2)+(3)")));
        assertEquals("-14", calculate(ExpressionEditor.toggleSign("2(3+4)")));
        assertEquals("-1", calculate(ExpressionEditor.toggleSign("2sin(30)")));
        assertEquals("-6", calculate(ExpressionEditor.toggleSign("(2)3")));
        assertEquals("-0.5", calculate(ExpressionEditor.toggleSign("sin(30)")));
        assertEquals("180", calculate(ExpressionEditor.toggleSign("200+10%")));
    }

    @Test
    public void decimalKeyStartsNumbersAndRejectsDuplicateOrExponentDots() {
        assertEquals("0.", ExpressionEditor.append("", "."));
        assertEquals("2+0.", ExpressionEditor.append("2+", "."));
        assertEquals("(0.", ExpressionEditor.append("(", "."));
        assertEquals("2.3", ExpressionEditor.append("2.3", "."));
        assertEquals("2.3+4.", ExpressionEditor.append("2.3+4", "."));
        assertEquals("1E+20", ExpressionEditor.append("1E+20", "."));
        assertEquals("1E-3", ExpressionEditor.append("1E-3", "."));
        assertEquals("1E+", ExpressionEditor.append("1E+", "."));
        assertEquals("1E", ExpressionEditor.append("1E", "."));
        assertEquals("2+1E-3", ExpressionEditor.append("2+1E-3", "."));
        assertEquals("π0.", ExpressionEditor.append("π", "."));
    }

    @Test
    public void scientificResultsRemainUsableForOperatorsAndSign() throws Exception {
        assertEquals("1E+20×", ExpressionEditor.append("1E+20", "×"));
        assertEquals("2E+20", calculate(ExpressionEditor.append("1E+20", "×") + "2"));
        assertEquals("−1E-3", ExpressionEditor.toggleSign("1E-3"));
        assertEquals("1E-3", ExpressionEditor.toggleSign("−1E-3"));
        assertEquals("2+−1E-3", ExpressionEditor.toggleSign("2+1E-3"));
        assertEquals("1.999", calculate(ExpressionEditor.toggleSign("2+1E-3")));
        assertEquals("1E-", ExpressionEditor.append("1E+", "−"));
        assertEquals("1E+", ExpressionEditor.append("1E-", "+"));
        assertEquals("1E+", ExpressionEditor.append("1E+", "×"));
    }

    @Test
    public void negativeTermsInsideGroupsDoNotUnwrapAsWholeGroupSigns() throws Exception {
        assertEquals("-1", calculate(ExpressionEditor.toggleSign("(−2+3)")));
        assertEquals("-2", calculate(ExpressionEditor.toggleSign("2(−2+3)")));
        assertEquals("6", calculate(ExpressionEditor.toggleSign("(−2×3)")));
        assertEquals("-1", calculate(ExpressionEditor.toggleSign("((−2+3))")));
        assertEquals("-1", calculate(ExpressionEditor.toggleSign("sin(−60+150)")));
        assertEquals("210", calculate(ExpressionEditor.toggleSign("200+(−10+5)%")));
        assertEquals("2", calculate(ExpressionEditor.toggleSign("(−2)")));
        assertEquals("0.5", calculate(ExpressionEditor.toggleSign("(−sin(30))")));
        String[] expressions = { "(−2+3)", "2(−2+3)", "(−2×3)", "((−2+3))", "sin(−60+150)", "200+(−10+5)%" };
        for (String expression : expressions) {
            assertEquals(expression, expression, ExpressionEditor.toggleSign(ExpressionEditor.toggleSign(expression)));
        }
    }

    @Test
    public void backspaceRemovesFunctionKeysAndSupportsEmptyInput() {
        assertEquals("2+", ExpressionEditor.backspace("2+sqrt("));
        assertEquals("", ExpressionEditor.backspace("sin("));
        assertEquals("sin(3", ExpressionEditor.backspace("sin(30"));
        assertEquals("1E+2", ExpressionEditor.backspace("1E+20"));
        assertEquals("", ExpressionEditor.backspace(""));
        assertEquals("", ExpressionEditor.backspace(null));
        assertEquals("2", ExpressionEditor.append("2", null));
    }

    private static String calculate(String expression) throws CalculatorEngine.CalculationException {
        return CalculatorEngine.evaluate(expression, true);
    }
}
