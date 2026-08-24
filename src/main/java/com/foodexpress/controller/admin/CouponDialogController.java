package com.foodexpress.controller.admin;

import java.math.BigDecimal;

import com.foodexpress.exception.AppException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Coupon;
import com.foodexpress.model.enums.CouponType;
import com.foodexpress.service.CouponService;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

/**
 * The create / edit dialog for a coupon.
 *
 * <p>The fields shown depend on the coupon type, because a percentage coupon and a fixed-amount
 * coupon need different numbers. All the rules about which combinations are valid belong to
 * {@link CouponService}.</p>
 */
public class CouponDialogController implements Navigator.DialogAware {

    private final CouponService couponService;

    @FXML private Label titleLabel;
    @FXML private VBox errorBox;
    @FXML private Label errorLabel;
    @FXML private TextField codeField;
    @FXML private ComboBox<CouponType> typeCombo;
    @FXML private TextField descriptionField;
    @FXML private VBox percentageBox;
    @FXML private TextField percentageField;
    @FXML private VBox amountBox;
    @FXML private TextField amountField;
    @FXML private VBox maxDiscountBox;
    @FXML private TextField maxDiscountField;
    @FXML private TextField minimumOrderField;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    private Stage dialogStage;
    private Coupon editing;
    private boolean saved;

    public CouponDialogController(CouponService couponService) {
        this.couponService = couponService;
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.dialogStage = stage;
    }

    @FXML
    private void initialize() {
        hideError();

        typeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(CouponType type) {
                return type == null ? "" : type.getLabel();
            }

            @Override
            public CouponType fromString(String text) {
                return null;
            }
        });
        typeCombo.getItems().setAll(CouponType.values());
        typeCombo.valueProperty().addListener((obs, old, value) -> showFieldsFor(value));

        saveButton.setOnAction(event -> onSave());
        cancelButton.setOnAction(event -> close());
    }

    /**
     * Configures the dialog before it is shown.
     *
     * @param existing the coupon being edited, or {@code null} to create a new one
     */
    public void prepare(Coupon existing) {
        this.editing = existing;

        titleLabel.setText(existing == null ? "Create coupon" : "Edit coupon");
        saveButton.setText(existing == null ? "Create coupon" : "Save changes");
        minimumOrderField.setText("0");

        if (existing == null) {
            typeCombo.getSelectionModel().select(CouponType.PERCENTAGE);
        } else {
            codeField.setText(existing.getCode());
            codeField.setDisable(true);
            typeCombo.getSelectionModel().select(existing.getType());
            descriptionField.setText(existing.getDescription());
            percentageField.setText(String.valueOf(existing.getPercentage()));
            amountField.setText(plain(existing.getAmount()));
            maxDiscountField.setText(existing.getMaxDiscount() == null ? ""
                    : plain(existing.getMaxDiscount()));
            minimumOrderField.setText(plain(existing.getMinimumOrder()));
        }

        showFieldsFor(typeCombo.getValue());
    }

    /** Shows only the fields the chosen coupon type actually uses. */
    private void showFieldsFor(CouponType type) {
        boolean percentage = type == CouponType.PERCENTAGE;
        boolean fixed = type == CouponType.FIXED_AMOUNT;

        percentageBox.setVisible(percentage);
        percentageBox.setManaged(percentage);
        maxDiscountBox.setVisible(percentage);
        maxDiscountBox.setManaged(percentage);
        amountBox.setVisible(fixed);
        amountBox.setManaged(fixed);
    }

    private void onSave() {
        hideError();
        try {
            CouponType type = typeCombo.getValue();
            if (type == null) {
                throw new ValidationException("Choose a coupon type.");
            }

            int percentage = type == CouponType.PERCENTAGE
                    ? parseWholeNumber(percentageField.getText(), "Percentage") : 0;
            BigDecimal amount = type == CouponType.FIXED_AMOUNT
                    ? parseAmount(amountField.getText(), "Discount amount") : MoneyUtil.ZERO;
            BigDecimal maxDiscount = type == CouponType.PERCENTAGE
                    && maxDiscountField.getText() != null
                    && !maxDiscountField.getText().isBlank()
                    ? parseAmount(maxDiscountField.getText(), "Maximum discount") : null;
            BigDecimal minimumOrder = minimumOrderField.getText() == null
                    || minimumOrderField.getText().isBlank()
                    ? MoneyUtil.ZERO
                    : parseAmount(minimumOrderField.getText(), "Minimum order");

            if (editing == null) {
                couponService.create(codeField.getText(), type, descriptionField.getText(),
                        percentage, amount, maxDiscount, minimumOrder);
            } else {
                couponService.update(editing.getId(), type, descriptionField.getText(),
                        percentage, amount, maxDiscount, minimumOrder);
            }

            saved = true;
            close();
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private static int parseWholeNumber(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        try {
            return Integer.parseInt(text.trim().replace("%", ""));
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a whole number, for example 20.");
        }
    }

    private static BigDecimal parseAmount(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        try {
            return MoneyUtil.of(text.trim().replace(",", "").replace("BDT", "").trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(
                    fieldName + " must be a number, for example 150 or 150.00.");
        }
    }

    private static String plain(BigDecimal amount) {
        return MoneyUtil.formatPlain(amount).replace(",", "");
    }

    /** Whether the dialog closed by saving rather than by cancelling. */
    public boolean isSaved() {
        return saved;
    }

    private void close() {
        if (dialogStage != null) {
            dialogStage.close();
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }

    private void hideError() {
        errorLabel.setText("");
        errorBox.setVisible(false);
        errorBox.setManaged(false);
    }
}
