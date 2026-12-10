package com.floatingcalculator.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Random;

public class CalculatorEngineTest {
    @Test
    public void basicArithmeticUsesDecimalsAndPrecedence() throws Exception {
        assertEquals("0.3", calculate("0.1+0.2"));
        assertEquals("14", calculate("2+3×4"));
        assertEquals("20", calculate("(2+3)*4"));
        assertEquals("3", calculate("12÷4"));
        assertEquals("-3", calculate("2−5"));
        assertEquals("0.3333333333333333", calculate("1/3"));
        assertEquals("0", calculate("-0"));
        assertEquals("0.75", calculate(".5+.25"));
    }

    @Test
    public void powersBindBeforeUnaryAndAssociateRight() throws Exception {
        assertEquals("-4", calculate("-2^2"));
        assertEquals("4", calculate("(-2)^2"));
        assertEquals("0.25", calculate("2^-2"));
        assertEquals("512", calculate("2^3^2"));
        assertEquals("0.01", calculate("0.1^2"));
        assertEquals("2", calculate("4^.5"));
        assertEquals("-8", calculate("(-2)^3"));
        assertEquals("4", calculate("--2^2"));
        assertEquals("-1", calculate("(-1)^10000000000000001"));
    }

    @Test
    public void percentagesUseLeftValueOnlyForDirectAdditionAndSubtraction() throws Exception {
        assertEquals("220", calculate("200+10%"));
        assertEquals("180", calculate("200-10%"));
        assertEquals("20", calculate("200×10%"));
        assertEquals("2000", calculate("200/10%"));
        assertEquals("242", calculate("200+10%+10%"));
        assertEquals("180", calculate("200+(-10%)"));
        assertEquals("220", calculate("200+(5+5)%"));
        assertEquals("200.2", calculate("200+10%*2"));
        assertEquals("0.1", calculate("10%"));
    }

    @Test
    public void implicitMultiplicationSupportsConstantsGroupsAndFunctions() throws Exception {
        assertEquals("14", calculate("2(3+4)"));
        assertEquals("21", calculate("(1+2)(3+4)"));
        assertEquals("6", calculate("(1+2)2"));
        assertEquals("6.283185307179586", calculate("2π"));
        assertEquals("5.43656365691809", calculate("2e"));
        assertEquals("8.43656365691809", calculate("2e+3"));
        assertEquals("6", calculate("2sqrt(9)"));
        assertEquals("6.283185307179586", calculate("2 pi"));
        assertEquals("6.283185307179586", calculate("π2"));
    }

    @Test
    public void scientificFunctionsHonorAngleModeAndDomains() throws Exception {
        assertEquals("3", calculate("sqrt(9)"));
        assertEquals("2", calculate("log(100)"));
        assertEquals("1", calculate("ln(e)"));
        assertEquals("0.5", calculate("sin(30)"));
        assertEquals("0", calculate("cos(90)"));
        assertEquals("1", calculate("tan(45)"));
        assertEquals("1", CalculatorEngine.evaluate("sin(π/2)", false));
        assertEquals("-1", CalculatorEngine.evaluate("cos(π)", false));
        assertEquals("1", calculate("sin(450)"));
        assertEquals("1E-16", CalculatorEngine.evaluate("sin(1E-16)", false));
        expectError("sqrt(-1)", "음수");
        expectError("log(0)", "로그");
        expectError("ln(-1)", "로그");
        expectError("tan(90)", "탄젠트");
        expectError("(-2)^.5", "음수");
    }

    @Test
    public void resultsCanBeReusedEvenWhenFormattedWithScientificNotation() throws Exception {
        assertEquals("1E+20", calculate("10000000000^2"));
        assertEquals("2E+20", calculate(calculate("10000000000^2") + "*2"));
        assertEquals("0.001", calculate("1E-3"));
        assertEquals("1000", calculate("1E3"));
        assertEquals("1E-9", calculate("0.000000001"));
        assertEquals("0.00000001", calculate("0.00000001"));
    }

    @Test
    public void previewSuppressesIncompleteInvalidAndOutOfRangeExpressions() {
        assertEquals("0.3", CalculatorEngine.preview("0.1+0.2", true));
        for (String expression : new String[] { "", "2+", "(", "sqrt(", "1/0", "1..2", "1 2", "abc(1)", "1E+", "2^1024" }) {
            assertEquals(expression, "", CalculatorEngine.preview(expression, true));
        }
        assertEquals("", CalculatorEngine.preview(null, true));
    }

    @Test
    public void invalidInputProvidesUsefulKoreanErrors() throws Exception {
        expectError("1/0", "0으로");
        expectError("0^-1", "0으로");
        expectError("1/(2-2)", "0으로");
        expectError("(1+2", "괄호");
        expectError("sqrt 9", "괄호");
        expectError("1@2", "기호");
        expectError("2^1024", "범위");
        expectError("1E309", "범위");
        expectError("1E-309", "범위");
        expectError("1E308*10", "범위");
        expectError("0.1^100000", "범위");
    }

    @Test
    public void boundedInputDepthAndWorkAvoidRunawayEvaluation() throws Exception {
        expectError(repeat("(", 70) + "1" + repeat(")", 70), "복잡");
        expectError(repeat("-", 70) + "1", "복잡");
        expectError(repeat("1+", 260) + "1", "깁");
        expectError(repeat("1+", 150) + "1", "많");
        expectError(repeat("9", 81), "깁");
        String largest = calculate("1E308");
        assertTrue(largest.length() < 50);
        assertFalse(largest.contains("Infinity"));
        assertFalse(largest.contains("NaN"));
    }

    @Test
    public void adjacentConstantAndFunctionKeysAreImplicitProducts() throws Exception {
        assertEquals("8.539734222673566", calculate("eπ"));
        assertEquals("7.389056098930649", calculate("ee"));
        assertEquals("1.359140914229523", calculate("ecos(60)"));
        assertEquals("9.869604401089357", calculate("pipi"));
    }

    @Test
    public void largeDecimalAnglesKeepTheirPhaseAndNearSingularTangentsRemainFinite() throws Exception {
        assertEquals("1", calculate("sin(360000000000000000000000000090)"));
        assertEquals("-1", calculate("cos(360000000000000000000000000180)"));
        assertEquals("-1", calculate("sin(-360000000000000000000000000090)"));
        assertTrue(Double.parseDouble(calculate("tan(89.9999999999999)")) > 1E14);
        expectError("tan(270)", "탄젠트");
        expectError("tan(450)", "탄젠트");
    }

    @Test
    public void nestedPercentagesFollowDocumentedDirectRightOperandRules() throws Exception {
        assertEquals("230", calculate("200+(10+5)%"));
        assertEquals("210", calculate("200+sqrt(25)%"));
        assertEquals("200.5", calculate("200+sqrt(25%)"));
        assertEquals("200.01", calculate("200+10%^2"));
        assertEquals("200.05", calculate("200+10%/2"));
        assertEquals("220", calculate("200−−10%"));
        assertEquals("0.001", calculate("10%%"));
        assertEquals("20", calculate("200(10%)"));
    }

    @Test
    public void whitespaceSignedPowersAndDecimalEdgesAreAccepted() throws Exception {
        assertEquals("2", calculate("  .5 × -2 + +3.  "));
        assertEquals("0.25", calculate("2 ^ −2"));
        assertEquals("0.0625", calculate("2^-2^2"));
        assertEquals("-0.25", calculate("−2^-2"));
        assertEquals("5", calculate("2--3"));
        assertEquals("3", calculate("2/2(1+2)"));
        assertEquals("0", calculate("sqrt(0)+ln(1)"));
    }

    @Test
    public void malformedTokensAndFunctionsFailWithCheckedErrors() throws Exception {
        String[] expressions = { null, "", " ", ")", "()", "(1))", "sin()", "sin(1,2)", "1.2.3", "1E999999999999999999999999999999999", "sqrt", "infinity", "NaN", "2^^3", "%10" };
        for (String expression : expressions) {
            try {
                calculate(expression);
                fail("Expected error for: " + expression);
            } catch (CalculatorEngine.CalculationException exception) {
                assertTrue(exception.getMessage().length() > 0);
            }
        }
    }

    @Test
    public void randomizedDecimalArithmeticMatchesIndependentExactDecimalCalculations() throws Exception {
        Random random = new Random(923717L);
        for (int index = 0; index < 300; index++) {
            BigDecimal left = BigDecimal.valueOf(random.nextInt(20001) - 10000, 2);
            BigDecimal right = BigDecimal.valueOf(random.nextInt(20001) - 10000, 2);
            BigDecimal factor = BigDecimal.valueOf(random.nextInt(2001) - 1000, 1);
            String expression = "(" + left.toPlainString() + "+" + right.toPlainString() + ")*" + factor.toPlainString();
            String expected = left.add(right).multiply(factor).stripTrailingZeros().toPlainString();
            assertEquals(expression, expected, calculate(expression));
            assertEquals(expected, calculate(calculate(expression)));
        }
    }

    @Test
    public void variedMalformedShortInputCannotEscapeAsUncheckedExceptions() throws Exception {
        Random random = new Random(44190L);
        String alphabet = "0123456789.+-*/^%()πeE sintq";
        for (int attempt = 0; attempt < 1000; attempt++) {
            StringBuilder expression = new StringBuilder();
            int length = 1 + random.nextInt(50);
            for (int index = 0; index < length; index++) {
                expression.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            try {
                String result = calculate(expression.toString());
                assertTrue(result.length() < 50);
                assertFalse(result.contains("NaN"));
                assertFalse(result.contains("Infinity"));
            } catch (CalculatorEngine.CalculationException expected) {
                assertTrue(expected.getMessage().length() > 0);
            }
        }
    }

    private static String calculate(String expression) throws CalculatorEngine.CalculationException {
        return CalculatorEngine.evaluate(expression, true);
    }

    private static void expectError(String expression, String messageFragment) throws Exception {
        try {
            calculate(expression);
            fail("Expected calculation error for: " + expression);
        } catch (CalculatorEngine.CalculationException exception) {
            assertTrue(exception.getMessage(), exception.getMessage().contains(messageFragment));
        }
    }

    private static String repeat(String value, int count) {
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < count; index++) {
            result.append(value);
        }
        return result.toString();
    }
}
