package com.floatingcalculator.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One state shared by the activity and overlay; all calls are on the main thread. */
public final class CalculatorState {
    private static CalculatorState instance;
    private final SharedPreferences preferences;
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    private final ArrayList<HistoryEntry> history = new ArrayList<>();
    private String expression;
    private String result;
    private String preview = "";
    private String error = "";
    private boolean degrees;
    private boolean evaluated;
    private static final int INPUT_LIMIT = 256;

    public static CalculatorState get(Context context) {
        if (instance == null) instance = new CalculatorState(context.getApplicationContext());
        return instance;
    }

    private CalculatorState(Context context) {
        preferences = context.getSharedPreferences("calculator", Context.MODE_PRIVATE);
        expression = preferences.getString("expression", "");
        if (expression.length() > INPUT_LIMIT) expression = "";
        result = preferences.getString("result", "");
        evaluated = preferences.getBoolean("evaluated", false) && !result.isEmpty();
        degrees = preferences.getBoolean("degrees", true);
        try {
            JSONArray stored = new JSONArray(preferences.getString("history", "[]"));
            for (int i = 0; i < Math.min(50, stored.length()); i++) {
                JSONObject entry = stored.getJSONObject(i);
                history.add(new HistoryEntry(entry.getString("expression"),
                        entry.getString("result"), entry.optLong("time")));
            }
        } catch (JSONException ignored) {
            history.clear();
        }
        updatePreview();
    }

    public String getExpression() { return expression; }
    public String getResult() { return evaluated ? result : ""; }
    public String getPreview() { return evaluated ? "" : preview; }
    public String getError() { return error; }
    public boolean isDegrees() { return degrees; }
    public void addListener(Runnable listener) { if (!listeners.contains(listener)) listeners.add(listener); }
    public void removeListener(Runnable listener) { listeners.remove(listener); }
    public List<HistoryEntry> getHistory() { return Collections.unmodifiableList(new ArrayList<>(history)); }

    public void input(String token) {
        if (token == null || token.isEmpty()) return;
        error = "";
        if (evaluated) {
            expression = isOperator(token) || "%".equals(token) || "^".equals(token) ? result : "";
            // A continued power applies to the displayed result as one base.
            // Freshly typed -3^2 still keeps unary minus below power precedence.
            if ("^".equals(token) && result.startsWith("-")) expression = "(" + result + ")";
            evaluated = false;
            result = "";
        }
        String next = ExpressionEditor.append(expression, token);
        if (next.length() > INPUT_LIMIT) {
            error = "수식이 너무 깁니다";
            notifyListeners();
            return;
        }
        expression = next;
        changed();
    }

    private static boolean isOperator(String token) {
        return token.length() == 1 && "+−-×÷*/^".contains(token);
    }

    public void backspace() {
        if (evaluated) {
            expression = result;
            evaluated = false;
            result = "";
        }
        expression = ExpressionEditor.backspace(expression);
        error = "";
        changed();
    }

    public void clear() {
        expression = "";
        result = "";
        evaluated = false;
        error = "";
        changed();
    }

    public void toggleSign() {
        if (evaluated) {
            expression = result;
            result = "";
            evaluated = false;
        }
        error = "";
        String next = ExpressionEditor.toggleSign(expression);
        if (next.length() <= INPUT_LIMIT) expression = next;
        else error = "수식이 너무 깁니다";
        changed();
    }

    public void toggleDegrees() {
        degrees = !degrees;
        error = "";
        // Re-evaluate the displayed formula when changing trigonometric units.
        if (evaluated) {
            evaluated = false;
            result = "";
        }
        changed();
    }

    public void evaluate() {
        if (expression.isEmpty() || evaluated) return;
        try {
            result = CalculatorEngine.evaluate(expression, degrees);
            evaluated = true;
            error = "";
            history.add(0, new HistoryEntry(expression, result, System.currentTimeMillis()));
            if (history.size() > 50) history.remove(history.size() - 1);
        } catch (CalculatorEngine.CalculationException exception) {
            error = exception.getMessage();
        }
        changed();
    }

    public void restore(HistoryEntry entry) {
        expression = entry.expression;
        result = entry.result;
        evaluated = true;
        error = "";
        changed();
    }

    public void clearHistory() {
        history.clear();
        changed();
    }

    private void updatePreview() {
        preview = evaluated || expression.isEmpty() ? "" : CalculatorEngine.preview(expression, degrees);
    }

    private void changed() {
        updatePreview();
        JSONArray stored = new JSONArray();
        for (HistoryEntry entry : history) {
            JSONObject item = new JSONObject();
            try {
                item.put("expression", entry.expression);
                item.put("result", entry.result);
                item.put("time", entry.time);
                stored.put(item);
            } catch (JSONException ignored) { }
        }
        preferences.edit().putString("expression", expression).putString("result", result)
                .putBoolean("evaluated", evaluated).putBoolean("degrees", degrees)
                .putString("history", stored.toString()).apply();
        notifyListeners();
    }

    private void notifyListeners() {
        for (Runnable listener : new ArrayList<>(listeners)) listener.run();
    }

    public static final class HistoryEntry {
        public final String expression;
        public final String result;
        public final long time;
        HistoryEntry(String expression, String result, long time) {
            this.expression = expression;
            this.result = result;
            this.time = time;
        }
    }
}
