package com.example.biodata;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;

public class Main extends Application {

    private static final String DB_URL = "jdbc:sqlite:biodata.db";
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private TextField tfNama, tfNim, tfTempatLahir, tfEmail, tfTelepon, tfHobi;
    private DatePicker dpTanggalLahir;
    private ToggleGroup tgGender;
    private RadioButton rbLaki, rbPerempuan;
    private ComboBox<String> cbProdi;
    private TextArea taAlamat;
    private Label lblBanner;
    private Label lblCount;

    private TabPane tabPane;
    private Tab tabForm;
    private Button btnSave;
    private Button btnCancelEdit;
    private Integer editingId = null;

    private final ObservableList<BiodataRow> rows = FXCollections.observableArrayList();
    private TableView<BiodataRow> tableView;
    private TextField tfSearch;

    @Override
    public void start(Stage stage) {
        initDatabase();

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setTop(createTopBar());

        lblBanner = new Label();
        lblBanner.setVisible(false);
        lblBanner.setManaged(false);
        lblBanner.setMaxWidth(Double.MAX_VALUE);
        lblBanner.setWrapText(true);

        tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        tabForm = new Tab("Input Data", createFormScroll());
        Tab tabDirectory = new Tab("Cari & Direktori", createDirectoryView());
        tabDirectory.setOnSelectionChanged(e -> {
            if (tabDirectory.isSelected()) {
                loadRows(tfSearch == null ? "" : tfSearch.getText());
            }
        });

        tabPane.getTabs().setAll(List.of(tabForm, tabDirectory));

        VBox center = new VBox(12, lblBanner, tabPane);
        center.setPadding(new Insets(16, 20, 20, 20));
        VBox.setVgrow(tabPane, Priority.ALWAYS);
        root.setCenter(center);

        loadRows("");

        Scene scene = new Scene(root, 980, 780);
        scene.getStylesheets().add(buildStylesheetDataUri());

        stage.setTitle("Direktori Data Diri · SQLite");
        stage.setMinWidth(740);
        stage.setMinHeight(580);
        stage.setScene(scene);
        stage.show();
    }

    private HBox createTopBar() {
        Label title = new Label("Direktori Data Diri Mahasiswa");
        title.getStyleClass().add("brand-title");

        Label sub = new Label("Penyimpanan lokal · biodata.db");
        sub.getStyleClass().add("brand-subtitle");

        VBox left = new VBox(2, title, sub);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        lblCount = new Label("0 data");
        lblCount.getStyleClass().add("db-badge");

        HBox bar = new HBox(12, left, spacer, lblCount);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    private ScrollPane createFormScroll() {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(14);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50);
        grid.getColumnConstraints().setAll(List.of(c1, c2));

        tfNama = input("Contoh: Arifin Firdaus");
        tfNim = input("240511030");
        tfTempatLahir = input("Sumber");

        dpTanggalLahir = new DatePicker();
        dpTanggalLahir.setPromptText("Pilih tanggal lahir");
        dpTanggalLahir.setMaxWidth(Double.MAX_VALUE);

        tgGender = new ToggleGroup();
        rbLaki = new RadioButton("Laki-laki");
        rbPerempuan = new RadioButton("Perempuan");
        rbLaki.setToggleGroup(tgGender);
        rbPerempuan.setToggleGroup(tgGender);
        rbLaki.setMinWidth(Region.USE_PREF_SIZE);
        rbPerempuan.setMinWidth(Region.USE_PREF_SIZE);

        HBox genderBox = new HBox(20, rbLaki, rbPerempuan);
        genderBox.setAlignment(Pos.CENTER_LEFT);
        genderBox.getStyleClass().add("gender-box");

        cbProdi = new ComboBox<>();
        cbProdi.getItems().setAll(List.of(
                "Teknik Informatika",
                "Sistem Informasi",
                "Rekayasa Perangkat Lunak",
                "Teknik Komputer"
        ));
        cbProdi.setPromptText("Pilih program studi");
        cbProdi.setMaxWidth(Double.MAX_VALUE);

        tfEmail = input("nama@kampus.ac.id");
        tfTelepon = input("081234567890");
        tfHobi = input("Opsional, pisahkan dengan koma");

        taAlamat = new TextArea();
        taAlamat.setPromptText("Jalan, RT/RW, Kecamatan, Kota");
        taAlamat.setPrefRowCount(3);
        taAlamat.setWrapText(true);

        grid.add(field("Nama Lengkap *", tfNama), 0, 0);
        grid.add(field("NIM *", tfNim), 1, 0);
        grid.add(field("Tempat Lahir *", tfTempatLahir), 0, 1);
        grid.add(field("Tanggal Lahir *", dpTanggalLahir), 1, 1);
        grid.add(field("Jenis Kelamin *", genderBox), 0, 2);
        grid.add(field("Program Studi *", cbProdi), 1, 2);
        grid.add(field("Email *", tfEmail), 0, 3);
        grid.add(field("Nomor Telepon *", tfTelepon), 1, 3);
        grid.add(field("Hobi", tfHobi), 0, 4, 2, 1);
        grid.add(field("Alamat *", taAlamat), 0, 5, 2, 1);

        btnSave = new Button("Simpan ke SQLite");
        btnSave.getStyleClass().add("btn-primary");
        btnSave.setOnAction(e -> handleSave());

        btnCancelEdit = new Button("Batal Edit");
        btnCancelEdit.getStyleClass().add("btn-secondary");
        btnCancelEdit.setVisible(false);
        btnCancelEdit.setManaged(false);
        btnCancelEdit.setOnAction(e -> handleCancelEdit());

        Button btnReset = new Button("Reset Form");
        btnReset.getStyleClass().add("btn-secondary");
        btnReset.setOnAction(e -> handleReset());

        Button btnExit = new Button("Keluar Aplikasi");
        btnExit.getStyleClass().add("btn-danger");
        btnExit.setOnAction(e -> Platform.exit());

        HBox actions = new HBox(10, btnSave, btnCancelEdit, btnReset, btnExit);
        actions.setPadding(new Insets(14, 0, 0, 0));

        VBox card = new VBox(16, grid, actions);
        card.getStyleClass().add("surface-card");

        ScrollPane sp = new ScrollPane(card);
        sp.setFitToWidth(true);
        sp.getStyleClass().add("clean-scroll");
        return sp;
    }

    private VBox createDirectoryView() {
        tfSearch = new TextField();
        tfSearch.setPromptText("Cari nama, NIM, email, atau program studi...");
        HBox.setHgrow(tfSearch, Priority.ALWAYS);
        tfSearch.textProperty().addListener((obs, oldV, newV) -> loadRows(newV));

        Button btnSearch = new Button("Cari Data");
        btnSearch.getStyleClass().add("btn-primary");
        btnSearch.setOnAction(e -> loadRows(tfSearch.getText()));

        Button btnEdit = new Button("Edit Data");
        btnEdit.getStyleClass().add("btn-secondary");
        btnEdit.setOnAction(e -> handleStartEdit());

        Button btnDelete = new Button("Hapus Terpilih");
        btnDelete.getStyleClass().add("btn-danger");
        btnDelete.setOnAction(e -> handleDeleteSelected());

        HBox bar = new HBox(10, tfSearch, btnSearch, btnEdit, btnDelete);
        bar.setAlignment(Pos.CENTER_LEFT);

        tableView = new TableView<>(rows);
        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tableView.setPlaceholder(new Label("Belum ada data di biodata.db atau tidak cocok dengan pencarian."));
        VBox.setVgrow(tableView, Priority.ALWAYS);

        tableView.getColumns().setAll(List.of(
                col("NIM", r -> r.nim),
                col("Nama Lengkap", r -> r.nama),
                col("Prodi", r -> r.prodi),
                col("Email", r -> r.email),
                col("Telepon", r -> r.telepon),
                col("Alamat", r -> r.alamat)
        ));

        tableView.setOnMouseClicked(e -> {
            BiodataRow selected = tableView.getSelectionModel().getSelectedItem();
            if (e.getClickCount() == 2 && selected != null) {
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle("Detail Data Diri");
                alert.setHeaderText(selected.nama + " (" + selected.nim + ")");
                alert.setContentText(
                        "TTL: " + selected.tempatLahir + ", " + selected.tanggalLahir + "\n" +
                        "Jenis Kelamin: " + selected.gender + "\n" +
                        "Program Studi: " + selected.prodi + "\n" +
                        "Email: " + selected.email + "\n" +
                        "Telepon: " + selected.telepon + "\n" +
                        "Hobi: " + selected.hobi + "\n" +
                        "Alamat: " + selected.alamat
                );
                alert.showAndWait();
            }
        });

        VBox card = new VBox(14, bar, tableView);
        card.getStyleClass().add("surface-card");
        return card;
    }

    private void handleStartEdit() {
        BiodataRow selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            banner("Pilih baris pada tabel terlebih dahulu untuk diedit.", false);
            return;
        }

        editingId = selected.id;
        tfNama.setText(selected.nama);
        tfNim.setText(selected.nim);
        tfTempatLahir.setText(selected.tempatLahir);

        try {
            dpTanggalLahir.setValue(LocalDate.parse(selected.tanggalLahir));
        } catch (DateTimeParseException ex) {
            dpTanggalLahir.setValue(null);
        }

        if ("Laki-laki".equals(selected.gender)) {
            tgGender.selectToggle(rbLaki);
        } else if ("Perempuan".equals(selected.gender)) {
            tgGender.selectToggle(rbPerempuan);
        } else {
            tgGender.selectToggle(null);
        }

        cbProdi.setValue(selected.prodi);
        tfEmail.setText(selected.email);
        tfTelepon.setText(selected.telepon);
        tfHobi.setText("-".equals(selected.hobi) ? "" : selected.hobi);
        taAlamat.setText(selected.alamat);

        setEditModeUi(true);
        tabPane.getSelectionModel().select(tabForm);
        banner("Mode edit aktif untuk " + selected.nama + " (" + selected.nim + ").", true);
    }

    private void handleCancelEdit() {
        exitEditMode();
        banner("Mode edit dibatalkan.", true);
    }

    private void exitEditMode() {
        editingId = null;
        setEditModeUi(false);
        handleReset();
    }

    private void setEditModeUi(boolean active) {
        if (btnSave != null) {
            btnSave.setText(active ? "Update Data" : "Simpan ke SQLite");
        }
        if (btnCancelEdit != null) {
            btnCancelEdit.setVisible(active);
            btnCancelEdit.setManaged(active);
        }
    }

    private void handleSave() {
        String nama = tfNama.getText().trim();
        String nim = tfNim.getText().trim();
        String tempat = tfTempatLahir.getText().trim();
        LocalDate tgl = dpTanggalLahir.getValue();
        String gender = rbLaki.isSelected() ? "Laki-laki" : (rbPerempuan.isSelected() ? "Perempuan" : null);
        String prodi = cbProdi.getValue();
        String email = tfEmail.getText().trim();
        String telp = tfTelepon.getText().trim();
        String hobi = tfHobi.getText().trim().isEmpty() ? "-" : tfHobi.getText().trim();
        String alamat = taAlamat.getText().trim();

        if (nama.isEmpty() || nim.isEmpty() || tempat.isEmpty() || tgl == null
                || gender == null || prodi == null || email.isEmpty() || telp.isEmpty() || alamat.isEmpty()) {
            banner("Semua field wajib (*) harus diisi.", false);
            return;
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            banner("Format email tidak valid (contoh: nama@kampus.ac.id).", false);
            return;
        }

        boolean isUpdate = (editingId != null);
        String sql = isUpdate
                ? """
                  UPDATE mahasiswa SET
                      nama_lengkap = ?, nim = ?, tempat_lahir = ?, tanggal_lahir = ?,
                      jenis_kelamin = ?, alamat = ?, email = ?, telepon = ?,
                      program_studi = ?, hobi = ?
                  WHERE id = ?
                  """
                : """
                  INSERT INTO mahasiswa (
                      nama_lengkap, nim, tempat_lahir, tanggal_lahir, jenis_kelamin,
                      alamat, email, telepon, program_studi, hobi
                  ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                  """;

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nama);
            ps.setString(2, nim);
            ps.setString(3, tempat);
            ps.setString(4, tgl.toString());
            ps.setString(5, gender);
            ps.setString(6, alamat);
            ps.setString(7, email);
            ps.setString(8, telp);
            ps.setString(9, prodi);
            ps.setString(10, hobi);
            if (isUpdate) {
                ps.setInt(11, editingId);
            }
            ps.executeUpdate();

            editingId = null;
            setEditModeUi(false);
            handleReset();
            loadRows(tfSearch == null ? "" : tfSearch.getText());
            banner(
                    isUpdate
                            ? "Data berhasil diperbarui di biodata.db."
                            : "Tersimpan ke biodata.db. Buka tab 'Cari & Direktori' untuk mencari data.",
                    true
            );
        } catch (SQLException ex) {
            banner("Gagal menyimpan ke SQLite: " + ex.getMessage(), false);
        }
    }

    private void handleDeleteSelected() {
        BiodataRow selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            banner("Pilih baris pada tabel terlebih dahulu.", false);
            return;
        }
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("DELETE FROM mahasiswa WHERE id = ?")) {
            ps.setInt(1, selected.id);
            ps.executeUpdate();
            if (editingId != null && editingId == selected.id) {
                exitEditMode();
            }
            loadRows(tfSearch.getText());
            banner("Data dihapus dari biodata.db.", true);
        } catch (SQLException ex) {
            banner("Gagal menghapus: " + ex.getMessage(), false);
        }
    }

    private void handleReset() {
        tfNama.clear();
        tfNim.clear();
        tfTempatLahir.clear();
        dpTanggalLahir.setValue(null);
        tgGender.selectToggle(null);
        cbProdi.setValue(null);
        tfEmail.clear();
        tfTelepon.clear();
        tfHobi.clear();
        taAlamat.clear();
    }

    private void initDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS mahasiswa (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        nama_lengkap TEXT NOT NULL,
                        nim TEXT NOT NULL,
                        tempat_lahir TEXT NOT NULL,
                        tanggal_lahir TEXT NOT NULL,
                        jenis_kelamin TEXT NOT NULL,
                        alamat TEXT NOT NULL,
                        email TEXT NOT NULL,
                        telepon TEXT NOT NULL,
                        program_studi TEXT NOT NULL,
                        hobi TEXT
                    )
                    """);
        } catch (SQLException ex) {
            banner("Gagal inisialisasi SQLite: " + ex.getMessage(), false);
        }
    }

    private void loadRows(String keyword) {
        rows.clear();
        String q = "%" + (keyword == null ? "" : keyword.trim()) + "%";
        String sql = """
                SELECT * FROM mahasiswa
                WHERE (? = '%%')
                   OR nama_lengkap LIKE ?
                   OR nim LIKE ?
                   OR email LIKE ?
                   OR program_studi LIKE ?
                ORDER BY id DESC
                """;
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 5; i++) ps.setString(i, q);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new BiodataRow(
                            rs.getInt("id"),
                            rs.getString("nim"),
                            rs.getString("nama_lengkap"),
                            rs.getString("tempat_lahir"),
                            rs.getString("tanggal_lahir"),
                            rs.getString("jenis_kelamin"),
                            rs.getString("program_studi"),
                            rs.getString("email"),
                            rs.getString("telepon"),
                            rs.getString("hobi"),
                            rs.getString("alamat")
                    ));
                }
            }
            refreshCountBadge();
        } catch (SQLException ex) {
            banner("Gagal memuat data: " + ex.getMessage(), false);
        }
    }

    private void refreshCountBadge() {
        if (lblCount == null) return;
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM mahasiswa")) {
            if (rs.next()) {
                lblCount.setText(rs.getInt(1) + " data");
            }
        } catch (SQLException ignored) {
        }
    }

    private void banner(String text, boolean ok) {
        lblBanner.setText(text);
        lblBanner.getStyleClass().removeAll("banner-ok", "banner-err");
        lblBanner.getStyleClass().add(ok ? "banner-ok" : "banner-err");
        lblBanner.setVisible(true);
        lblBanner.setManaged(true);
    }

    private TextField input(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        return tf;
    }

    private VBox field(String label, javafx.scene.Node node) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        return new VBox(6, l, node);
    }

    private TableColumn<BiodataRow, String> col(String title, java.util.function.Function<BiodataRow, String> getter) {
        TableColumn<BiodataRow, String> c = new TableColumn<>(title);
        c.setCellValueFactory(data -> new SimpleStringProperty(getter.apply(data.getValue())));
        return c;
    }

    private String buildStylesheetDataUri() {
        String css = """
                .app-root {
                    -fx-background-color: #EEF2F8;
                    -fx-font-family: 'Segoe UI', system-ui, sans-serif;
                }
                .topbar {
                    -fx-background-color: linear-gradient(to right, #1E3A8A, #2447D8);
                    -fx-padding: 16 24;
                }
                .brand-title {
                    -fx-text-fill: #FFFFFF;
                    -fx-font-size: 20px;
                    -fx-font-weight: bold;
                }
                .brand-subtitle {
                    -fx-text-fill: #DBEAFE;
                    -fx-font-size: 12px;
                }
                .db-badge {
                    -fx-background-color: rgba(255, 255, 255, 0.18);
                    -fx-text-fill: #FFFFFF;
                    -fx-font-weight: bold;
                    -fx-padding: 6 12;
                    -fx-background-radius: 999;
                }
                .clean-scroll, .clean-scroll > .viewport {
                    -fx-background-color: transparent;
                }
                .surface-card {
                    -fx-background-color: #FFFFFF;
                    -fx-padding: 22;
                    -fx-background-radius: 12;
                    -fx-border-color: #CBD5E1;
                    -fx-border-radius: 12;
                }
                .field-label {
                    -fx-text-fill: #0F172A;
                    -fx-font-weight: bold;
                    -fx-font-size: 13px;
                }
                .gender-box {
                    -fx-background-color: #F8FAFC;
                    -fx-border-color: #CBD5E1;
                    -fx-border-radius: 8;
                    -fx-background-radius: 8;
                    -fx-padding: 8 12;
                }
                .radio-button {
                    -fx-text-fill: #0F172A;
                    -fx-font-size: 13px;
                }
                .radio-button:selected .radio .dot {
                    -fx-background-color: #2447D8;
                }
                .text-field, .text-area, .combo-box, .date-picker {
                    -fx-background-color: #FFFFFF;
                    -fx-text-fill: #0F172A;
                    -fx-border-color: #CBD5E1;
                    -fx-border-radius: 8;
                    -fx-background-radius: 8;
                    -fx-font-size: 13px;
                }
                .text-field:focused, .text-area:focused, .combo-box:focused, .date-picker:focused {
                    -fx-border-color: #2447D8;
                    -fx-border-width: 1.5;
                }
                .tab-pane .tab-header-area .tab-header-background {
                    -fx-background-color: #FFFFFF;
                    -fx-border-color: #CBD5E1;
                    -fx-border-width: 0 0 1 0;
                }
                .tab-pane .tab {
                    -fx-background-color: #E2E8F0;
                    -fx-padding: 8 18;
                    -fx-background-radius: 8 8 0 0;
                }
                .tab-pane .tab .tab-label {
                    -fx-text-fill: #334155;
                    -fx-font-weight: bold;
                }
                .tab-pane .tab:selected {
                    -fx-background-color: #2447D8;
                }
                .tab-pane .tab:selected .tab-label {
                    -fx-text-fill: #FFFFFF;
                }
                .btn-primary {
                    -fx-background-color: #2447D8;
                    -fx-text-fill: #FFFFFF;
                    -fx-font-weight: bold;
                    -fx-padding: 10 18;
                    -fx-background-radius: 8;
                    -fx-cursor: hand;
                }
                .btn-primary:hover {
                    -fx-background-color: #1D3AB5;
                }
                .btn-secondary {
                    -fx-background-color: #EFF6FF;
                    -fx-text-fill: #1E40AF;
                    -fx-border-color: #BFDBFE;
                    -fx-border-radius: 8;
                    -fx-font-weight: bold;
                    -fx-padding: 10 16;
                    -fx-cursor: hand;
                }
                .btn-danger {
                    -fx-background-color: #FEF2F2;
                    -fx-text-fill: #B91C1C;
                    -fx-border-color: #FECACA;
                    -fx-border-radius: 8;
                    -fx-font-weight: bold;
                    -fx-padding: 10 16;
                    -fx-cursor: hand;
                }
                .banner-ok {
                    -fx-background-color: #EFF6FF;
                    -fx-text-fill: #1E40AF;
                    -fx-border-color: #93C5FD;
                    -fx-border-radius: 8;
                    -fx-background-radius: 8;
                    -fx-padding: 10 14;
                    -fx-font-weight: bold;
                }
                .banner-err {
                    -fx-background-color: #FEF2F2;
                    -fx-text-fill: #B91C1C;
                    -fx-border-color: #FECACA;
                    -fx-border-radius: 8;
                    -fx-background-radius: 8;
                    -fx-padding: 10 14;
                    -fx-font-weight: bold;
                }
                .table-view {
                    -fx-border-color: #CBD5E1;
                    -fx-border-radius: 8;
                    -fx-background-radius: 8;
                }
                .table-view .column-header-background {
                    -fx-background-color: #EFF6FF;
                }
                .table-view .column-header .label {
                    -fx-text-fill: #1E3A8A;
                    -fx-font-weight: bold;
                }
                """;
        return "data:text/css," + URLEncoder.encode(css, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public static void main(String[] args) {
        launch(args);
    }

    private record BiodataRow(
            int id, String nim, String nama, String tempatLahir, String tanggalLahir,
            String gender, String prodi, String email, String telepon, String hobi, String alamat
    ) {}
}
