package com.umc;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class MainApp extends Application {

    private double operand1 = 0;
    private String operator = "";
    private boolean newNumber = true;
    private boolean isError = false;

    private Label expressionLabel;
    private TextField display;

    // String kosong = sel yang sudah ditempati tombol lebar/tinggi di sebelah/atasnya
    private static final String[][] TOMBOL = {
        {"C", "±", "÷", "×"},
        {"7", "8", "9", "-"},
        {"4", "5", "6", "+"},
        {"1", "2", "3", "="},
        {"0", "", ".", ""}
    };

    @Override
    public void start(Stage stage) {
        VBox displayBox = createDisplayBox();
        GridPane grid = createGridPane();
        VBox.setVgrow(grid, Priority.ALWAYS);

        VBox root = new VBox(12, displayBox, grid);
        root.setPadding(new Insets(16));

        BorderPane pane = new BorderPane(root);
        Scene scene = new Scene(pane, 360, 485);

        stage.setTitle("Kalkulator JavaFX");
        stage.setScene(scene);
        stage.show();
    }

    private VBox createDisplayBox() {
        expressionLabel = new Label("");
        expressionLabel.setMaxWidth(Double.MAX_VALUE);
        expressionLabel.setAlignment(Pos.CENTER_RIGHT);
        expressionLabel.setMinHeight(22);
        expressionLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #64748b; -fx-padding: 0 6px 0 0;");

        display = new TextField("0");
        display.setEditable(false);
        // Mencegah layar difokus/disentuh sehingga penanda biru tidak muncul
        display.setFocusTraversable(false);
        display.setMouseTransparent(true);
        display.setAlignment(Pos.CENTER_RIGHT);
        display.setStyle(
            "-fx-font-size: 28px;" +
            "-fx-font-weight: bold;" +
            "-fx-padding: 6px 10px;" +
            "-fx-background-color: transparent;" +
            "-fx-border-color: transparent;"
        );

        VBox box = new VBox(2, expressionLabel, display);
        box.setPadding(new Insets(8));
        box.setStyle(
            "-fx-background-color: #ffffff;" +
            "-fx-border-color: #cbd5e1;" +
            "-fx-border-radius: 8px;" +
            "-fx-background-radius: 8px;"
        );
        return box;
    }

    private GridPane createGridPane() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(4, 0, 0, 0));

        for (int c = 0; c < 4; c++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(25);
            col.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(col);
        }

        for (int r = 0; r < TOMBOL.length; r++) {
            RowConstraints row = new RowConstraints();
            row.setPercentHeight(100.0 / TOMBOL.length);
            row.setVgrow(Priority.ALWAYS);
            grid.getRowConstraints().add(row);
        }

        for (int r = 0; r < TOMBOL.length; r++) {
            for (int c = 0; c < TOMBOL[r].length; c++) {
                String label = TOMBOL[r][c];
                if (label.isEmpty()) {
                    continue;
                }

                Button btn = new Button(label);
                btn.setMaxWidth(Double.MAX_VALUE);
                btn.setMaxHeight(Double.MAX_VALUE);
                btn.setMinHeight(58);
                btn.setStyle(styleForButton(label));

                if ("0".equals(label)) {
                    GridPane.setColumnSpan(btn, 2);
                }
                if ("=".equals(label)) {
                    GridPane.setRowSpan(btn, 2);
                }

                btn.setOnAction(e -> handleTombol(label));
                grid.add(btn, c, r);
            }
        }

        return grid;
    }

    private String styleForButton(String label) {
        String base = "-fx-font-size: 18px; -fx-background-radius: 6px;";
        if ("=".equals(label)) {
            return base + "-fx-background-color: #0066cc; -fx-text-fill: white;";
        }
        if ("C".equals(label)) {
            return base + "-fx-background-color: #e74c3c; -fx-text-fill: white;";
        }
        return base + "-fx-background-color: #e2e8f0; -fx-text-fill: #0f172a;";
    }

    private void handleTombol(String label) {
        switch (label) {
            case "C" -> resetCalculator();
            case "±" -> toggleSign();
            case "+", "-", "×", "÷" -> selectOperator(label);
            case "=" -> evaluateEquals();
            case "." -> appendDecimal();
            default -> appendDigit(label);
        }
    }

    private void resetCalculator() {
        display.setText("0");
        expressionLabel.setText("");
        operand1 = 0;
        operator = "";
        newNumber = true;
        isError = false;
    }

    private void toggleSign() {
        if (isError) {
            return;
        }
        double value = Double.parseDouble(display.getText());
        if (value == 0) {
            display.setText("0");
            return;
        }
        display.setText(formatHasil(-value));
    }

    private void selectOperator(String nextOperator) {
        if (isError) {
            resetCalculator();
        }
        if (!operator.isEmpty() && !newNumber) {
            hitung();
            if (isError) {
                return;
            }
        }
        operand1 = Double.parseDouble(display.getText());
        operator = nextOperator;
        newNumber = true;
        expressionLabel.setText(formatHasil(operand1) + " " + operator);
    }

    private void evaluateEquals() {
        if (isError || operator.isEmpty()) {
            return;
        }
        double operand2 = Double.parseDouble(display.getText());
        String ekspresi = formatHasil(operand1) + " " + operator + " " + formatHasil(operand2) + " =";

        hitung(operand2);
        if (!isError) {
            expressionLabel.setText(ekspresi);
        }
        operator = "";
    }

    private void appendDecimal() {
        if (isError) {
            resetCalculator();
        }
        if (newNumber) {
            display.setText("0.");
            newNumber = false;
        } else if (!display.getText().contains(".")) {
            display.appendText(".");
        }
    }

    private void appendDigit(String digit) {
        if (isError) {
            resetCalculator();
        }
        if (newNumber) {
            display.setText(digit);
            newNumber = false;
        } else if ("0".equals(display.getText())) {
            display.setText(digit);
        } else {
            display.appendText(digit);
        }
    }

    private void hitung() {
        double operand2 = Double.parseDouble(display.getText());
        hitung(operand2);
    }

    private void hitung(double operand2) {
        double hasil;

        switch (operator) {
            case "+" -> hasil = operand1 + operand2;
            case "-" -> hasil = operand1 - operand2;
            case "×" -> hasil = operand1 * operand2;
            case "÷" -> {
                if (operand2 == 0) {
                    expressionLabel.setText(formatHasil(operand1) + " ÷ 0 =");
                    display.setText("Error: div by 0");
                    operand1 = 0;
                    operator = "";
                    newNumber = true;
                    isError = true;
                    return;
                }
                hasil = operand1 / operand2;
            }
            default -> {
                return;
            }
        }

        operand1 = hasil;
        display.setText(formatHasil(hasil));
        newNumber = true;
    }

    private String formatHasil(double nilai) {
        if (nilai == (long) nilai) {
            return String.valueOf((long) nilai);
        }
        return String.valueOf(nilai);
    }

    public static void main(String[] args) {
        launch(args);
    }
}