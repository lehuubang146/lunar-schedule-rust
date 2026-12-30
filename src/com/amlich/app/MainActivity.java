package com.amlich.app;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.amlich.core.LunarCalendar;
import com.amlich.core.LunarDate;
import com.amlich.core.NoteValidation;
import com.amlich.core.ThemePalette;
import com.amlich.core.UpdateLogic;

import java.util.Calendar;
import java.util.List;
import java.util.Set;

/**
 * Swiss-Zen monochrome redesign of Âm Lịch.
 *
 * Design principles applied:
 * - Zero nested cards: open architectural bands divided by 1dp hairlines on #000000 / #FFFFFF.
 * - Strict achromatic palette (R == G == B) with WCAG 2.1 AA >= 4.5:1 on every text role.
 * - Authored single-stroke VectorDrawable icons (zero Unicode/emoji glyph substitutes).
 * - Minimum 48x48dp touch targets with native RippleDrawable tactile feedback.
 * - Tabular numerals ("tnum") across all calendar cells, hero date, and times.
 * - Adaptive 520dp max content width centered on tablets and landscape screens.
 * - Fixed recycled 42-cell grid for buttery 60fps performance on low-end phones.
 */
public final class MainActivity extends Activity {
    private static final int REQ_POST_NOTIFICATIONS = 101;
    private static final int MAX_CONTENT_WIDTH_DP = 520;
    private static final String[] WEEKDAY_SHORT = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    private boolean darkMode;
    private ThemePalette palette;

    private int todayDay;
    private int todayMonth;
    private int todayYear;

    private int viewMonth;
    private int viewYear;
    private int selDay;
    private int selMonth;
    private int selYear;

    private boolean draftRemindEnabled = true;
    private int draftHour = NoteValidation.DEFAULT_REMINDER_HOUR;
    private int draftMinute = NoteValidation.DEFAULT_REMINDER_MINUTE;

    private float density;
    private float swipeStartX;
    private float swipeStartY;
    private boolean swipeInGrid;
    private final int[] gridLoc = new int[2];

    // Reusable UI references
    private FrameLayout rootLayout;
    private ScrollView scrollView;
    private LinearLayout contentColumn;

    private TextView tvMonthTitle;
    private TextView tvMonthLunarRange;
    private TextView btnToday;
    private FrameLayout btnThemeWrap;
    private ImageView ivThemeIcon;

    private LinearLayout updateBanner;
    private ImageView ivUpdateIcon;
    private TextView tvUpdateBanner;
    private UpdateLogic.ReleaseInfo availableUpdate;

    private View divAfterHeader;
    private FrameLayout btnPrevWrap;
    private ImageView ivPrevIcon;
    private FrameLayout btnNextWrap;
    private ImageView ivNextIcon;
    private LinearLayout gridBox;
    private final TextView[] weekdayHeaders = new TextView[7];
    private final CellHolder[] cells = new CellHolder[42];

    private View divAfterGrid;
    private LinearLayout heroBand;
    private TextView tvDetailLunarDay;
    private TextView tvDetailLunarTitle;
    private TextView tvDetailSolar;
    private LinearLayout heroBadgeRow;
    private TextView tvDetailTodayBadge;
    private TextView tvDetailLunarBadge;

    private View divAfterHero;
    private View ledgerRowDiv;
    private View ledgerColDiv1;
    private View ledgerColDiv2;
    private TextView tvCanChiDayLabel;
    private TextView tvCanChiDayVal;
    private TextView tvCanChiMonthLabel;
    private TextView tvCanChiMonthVal;
    private TextView tvTietKhiLabel;
    private TextView tvTietKhiVal;
    private TextView tvHourTyLabel;
    private TextView tvHourTyVal;

    private View divAfterLedger;
    private TextView tvHoangDaoLabel;
    private final TextView[] hoangDaoChips = new TextView[6];

    private View divAfterHoangDao;
    private TextView tvNotesTitle;
    private TextView tvNotesCount;
    private EditText etNoteInput;
    private FrameLayout btnAddWrap;
    private ImageView ivAddIcon;
    private LinearLayout btnBellToggle;
    private ImageView ivBellIcon;
    private TextView tvBellLabel;
    private LinearLayout btnTimePill;
    private ImageView ivClockIcon;
    private TextView tvTimeLabel;
    private LinearLayout notesListContainer;

    private View divAfterNotes;
    private TextView tvFooterVersion;

    private static final class CellHolder {
        LinearLayout root;
        TextView solar;
        TextView lunar;
        View dot;
        View specialMark;
        int day;
        int month;
        int year;
        boolean inCurrentMonth;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        darkMode = Prefs.isDarkMode(this);
        palette = ThemePalette.of(darkMode);

        refreshToday();
        selDay = todayDay;
        selMonth = todayMonth;
        selYear = todayYear;
        viewMonth = todayMonth;
        viewYear = todayYear;
        applyIntentDate(getIntent());

        ReminderReceiver.ensureChannel(this);
        ReminderScheduler.scheduleMidnightWidgetUpdate(this);

        buildUi();
        applyTheme();
        renderAll(false);
        checkForUpdates(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (applyIntentDate(intent)) {
            renderAll(false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        int oldD = todayDay;
        int oldM = todayMonth;
        int oldY = todayYear;
        refreshToday();
        if (oldD != todayDay || oldM != todayMonth || oldY != todayYear) {
            renderAll(false);
            LunarWidgetProvider.updateAll(this);
        }
        checkForUpdates(false);
    }

    private void refreshToday() {
        Calendar now = Calendar.getInstance();
        todayDay = now.get(Calendar.DAY_OF_MONTH);
        todayMonth = now.get(Calendar.MONTH) + 1;
        todayYear = now.get(Calendar.YEAR);
    }

    private boolean applyIntentDate(Intent intent) {
        if (intent == null) {
            return false;
        }
        String key = intent.getStringExtra(ReminderScheduler.EXTRA_DATE_KEY);
        if (key == null) {
            return false;
        }
        try {
            int[] dmy = NoteValidation.parseDateKey(key);
            selDay = dmy[0];
            selMonth = dmy[1];
            selYear = dmy[2];
            viewMonth = dmy[1];
            viewYear = dmy[2];
            return true;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private void buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Edge-to-edge system bar, cutout, and IME insets on API 24-37
        rootLayout.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            int left;
            int right;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars()
                                | WindowInsets.Type.displayCutout()
                                | WindowInsets.Type.ime());
                top = bars.top;
                bottom = bars.bottom;
                left = bars.left;
                right = bars.right;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
                left = insets.getSystemWindowInsetLeft();
                right = insets.getSystemWindowInsetRight();
            }
            v.setPadding(left, top, right, bottom);
            return insets;
        });

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setVerticalScrollBarEnabled(false);
        rootLayout.addView(scrollView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Center content cleanly at max 520dp on tablets / landscape
        FrameLayout scrollCenter = new FrameLayout(this);
        scrollView.addView(scrollCenter, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int maxW = dp(MAX_CONTENT_WIDTH_DP);
        int colWidth = screenW > maxW ? maxW : ViewGroup.LayoutParams.MATCH_PARENT;

        contentColumn = new LinearLayout(this);
        contentColumn.setOrientation(LinearLayout.VERTICAL);
        contentColumn.setPadding(dp(16), dp(12), dp(16), dp(28));
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(colWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;
        scrollCenter.addView(contentColumn, colLp);

        // --- 1. Header Band ---
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, dp(2), 0, dp(14));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        tvMonthTitle = makeText(24, true, true);
        tvMonthTitle.setLetterSpacing(-0.02f);
        tvMonthTitle.setIncludeFontPadding(false);
        tvMonthLunarRange = makeText(13, false, false);
        tvMonthLunarRange.setPadding(0, dp(3), 0, 0);
        titleCol.addView(tvMonthTitle);
        titleCol.addView(tvMonthLunarRange);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnToday = makeText(13, true, false);
        btnToday.setText("Hôm nay");
        btnToday.setGravity(Gravity.CENTER);
        btnToday.setMinHeight(dp(48));
        btnToday.setPadding(dp(14), 0, dp(14), 0);
        btnToday.setContentDescription("Chuyển về ngày hôm nay");
        btnToday.setOnClickListener(v -> jumpToToday());
        LinearLayout.LayoutParams lpToday = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        lpToday.rightMargin = dp(8);
        topBar.addView(btnToday, lpToday);

        btnThemeWrap = new FrameLayout(this);
        ivThemeIcon = new ImageView(this);
        ivThemeIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        FrameLayout.LayoutParams themeIconLp = new FrameLayout.LayoutParams(dp(20), dp(20));
        themeIconLp.gravity = Gravity.CENTER;
        btnThemeWrap.addView(ivThemeIcon, themeIconLp);
        btnThemeWrap.setOnClickListener(v -> toggleTheme());
        topBar.addView(btnThemeWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));

        contentColumn.addView(topBar, matchWrap());

        // --- In-App Update Banner (only visible when a newer GitHub Release exists) ---
        updateBanner = new LinearLayout(this);
        updateBanner.setOrientation(LinearLayout.HORIZONTAL);
        updateBanner.setGravity(Gravity.CENTER);
        updateBanner.setMinimumHeight(dp(48));
        updateBanner.setPadding(dp(14), dp(10), dp(14), dp(10));
        updateBanner.setVisibility(View.GONE);
        updateBanner.setOnClickListener(v -> {
            if (availableUpdate != null) {
                UpdateChecker.showUpdateDialog(this, availableUpdate, darkMode);
            }
        });
        ivUpdateIcon = new ImageView(this);
        ivUpdateIcon.setImageResource(R.drawable.ic_download);
        LinearLayout.LayoutParams updIconLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        updIconLp.rightMargin = dp(8);
        updateBanner.addView(ivUpdateIcon, updIconLp);
        tvUpdateBanner = makeText(13, true, true);
        updateBanner.addView(tvUpdateBanner);
        LinearLayout.LayoutParams updLp = matchWrap();
        updLp.bottomMargin = dp(12);
        contentColumn.addView(updateBanner, updLp);

        divAfterHeader = makeHairline(true);
        contentColumn.addView(divAfterHeader, matchWrap());

        // --- 2. Calendar Grid Band (flat on canvas, zero box border!) ---
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER_VERTICAL);
        navRow.setPadding(0, dp(4), 0, dp(4));

        btnPrevWrap = makeIconButton(R.drawable.ic_chevron_left, "Tháng trước", v -> shiftMonth(-1));
        ivPrevIcon = (ImageView) btnPrevWrap.getChildAt(0);
        btnNextWrap = makeIconButton(R.drawable.ic_chevron_right, "Tháng sau", v -> shiftMonth(1));
        ivNextIcon = (ImageView) btnNextWrap.getChildAt(0);

        LinearLayout weekRow = new LinearLayout(this);
        weekRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 7; i++) {
            TextView w = makeText(12, i == 6, false);
            w.setText(WEEKDAY_SHORT[i]);
            w.setGravity(Gravity.CENTER);
            weekdayHeaders[i] = w;
            weekRow.addView(w, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        navRow.addView(btnPrevWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));
        navRow.addView(weekRow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navRow.addView(btnNextWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));
        contentColumn.addView(navRow, matchWrap());

        // Recycled 6x7 day matrix (>= 48dp cell height)
        gridBox = new LinearLayout(this);
        gridBox.setOrientation(LinearLayout.VERTICAL);
        gridBox.setPadding(0, 0, 0, dp(12));

        for (int r = 0; r < 6; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 7; c++) {
                final int idx = r * 7 + c;
                CellHolder h = new CellHolder();
                h.root = new LinearLayout(this);
                h.root.setOrientation(LinearLayout.VERTICAL);
                h.root.setGravity(Gravity.CENTER);
                h.root.setMinimumHeight(dp(50));
                h.root.setPadding(0, dp(5), 0, dp(4));

                h.solar = makeText(15, true, true);
                h.solar.setGravity(Gravity.CENTER);
                h.solar.setIncludeFontPadding(false);

                h.lunar = makeText(10.5f, false, true);
                h.lunar.setGravity(Gravity.CENTER);
                h.lunar.setIncludeFontPadding(false);
                h.lunar.setPadding(0, dp(2), 0, 0);

                h.specialMark = new View(this);
                LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(dp(12), dp(1.5f));
                smLp.topMargin = dp(2);

                h.dot = new View(this);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(4), dp(4));
                dotLp.topMargin = dp(2);

                h.root.addView(h.solar);
                h.root.addView(h.lunar);
                h.root.addView(h.specialMark, smLp);
                h.root.addView(h.dot, dotLp);

                h.root.setOnClickListener(v -> onCellClicked(idx));
                cells[idx] = h;

                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cellLp.setMargins(dp(1), dp(2), dp(1), dp(2));
                row.addView(h.root, cellLp);
            }
            gridBox.addView(row, matchWrap());
        }
        contentColumn.addView(gridBox, matchWrap());

        divAfterGrid = makeHairline(true);
        contentColumn.addView(divAfterGrid, matchWrap());

        // --- 3. Selected Date Editorial Hero Band ---
        heroBand = new LinearLayout(this);
        heroBand.setOrientation(LinearLayout.HORIZONTAL);
        heroBand.setGravity(Gravity.CENTER_VERTICAL);
        heroBand.setPadding(0, dp(18), 0, dp(18));

        tvDetailLunarDay = makeText(56, true, true);
        tvDetailLunarDay.setLetterSpacing(-0.03f);
        tvDetailLunarDay.setIncludeFontPadding(false);
        LinearLayout.LayoutParams heroNumLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroNumLp.rightMargin = dp(16);
        heroBand.addView(tvDetailLunarDay, heroNumLp);

        LinearLayout heroMeta = new LinearLayout(this);
        heroMeta.setOrientation(LinearLayout.VERTICAL);

        tvDetailLunarTitle = makeText(16, true, false);
        heroMeta.addView(tvDetailLunarTitle);

        tvDetailSolar = makeText(13, false, true);
        tvDetailSolar.setPadding(0, dp(3), 0, 0);
        heroMeta.addView(tvDetailSolar);

        heroBadgeRow = new LinearLayout(this);
        heroBadgeRow.setOrientation(LinearLayout.HORIZONTAL);
        heroBadgeRow.setPadding(0, dp(8), 0, 0);

        tvDetailTodayBadge = makeStatusTag("Hôm nay");
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbLp.rightMargin = dp(6);
        heroBadgeRow.addView(tvDetailTodayBadge, tbLp);

        tvDetailLunarBadge = makeStatusTag("Rằm");
        heroBadgeRow.addView(tvDetailLunarBadge);
        heroMeta.addView(heroBadgeRow);

        heroBand.addView(heroMeta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        contentColumn.addView(heroBand, matchWrap());

        divAfterHero = makeHairline(true);
        contentColumn.addView(divAfterHero, matchWrap());

        // --- 4. Can Chi & Tiet Khi Hairline Ledger (2x2, zero nested boxes) ---
        LinearLayout ledgerRow1 = new LinearLayout(this);
        ledgerRow1.setOrientation(LinearLayout.HORIZONTAL);
        tvCanChiDayLabel = makeText(12, false, false);
        tvCanChiDayLabel.setText("Ngày");
        tvCanChiDayVal = makeText(14, true, false);
        tvCanChiMonthLabel = makeText(12, false, false);
        tvCanChiMonthLabel.setText("Tháng");
        tvCanChiMonthVal = makeText(14, true, false);
        ledgerColDiv1 = makeHairline(false);
        ledgerRow1.addView(makeLedgerCell(tvCanChiDayLabel, tvCanChiDayVal, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ledgerRow1.addView(ledgerColDiv1, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));
        ledgerRow1.addView(makeLedgerCell(tvCanChiMonthLabel, tvCanChiMonthVal, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        contentColumn.addView(ledgerRow1, matchWrap());

        ledgerRowDiv = makeHairline(true);
        contentColumn.addView(ledgerRowDiv, matchWrap());

        LinearLayout ledgerRow2 = new LinearLayout(this);
        ledgerRow2.setOrientation(LinearLayout.HORIZONTAL);
        tvTietKhiLabel = makeText(12, false, false);
        tvTietKhiLabel.setText("Tiết khí");
        tvTietKhiVal = makeText(14, true, false);
        tvHourTyLabel = makeText(12, false, false);
        tvHourTyLabel.setText("Giờ Tý");
        tvHourTyVal = makeText(14, true, false);
        ledgerColDiv2 = makeHairline(false);
        ledgerRow2.addView(makeLedgerCell(tvTietKhiLabel, tvTietKhiVal, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ledgerRow2.addView(ledgerColDiv2, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));
        ledgerRow2.addView(makeLedgerCell(tvHourTyLabel, tvHourTyVal, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        contentColumn.addView(ledgerRow2, matchWrap());

        divAfterLedger = makeHairline(true);
        contentColumn.addView(divAfterLedger, matchWrap());

        // --- 5. Giờ Hoàng Đạo (6 scannable monochrome chips in crisp 3x2 grid) ---
        LinearLayout hdSection = new LinearLayout(this);
        hdSection.setOrientation(LinearLayout.VERTICAL);
        hdSection.setPadding(0, dp(16), 0, dp(16));

        tvHoangDaoLabel = makeText(12, false, false);
        tvHoangDaoLabel.setText("Giờ hoàng đạo");
        tvHoangDaoLabel.setPadding(0, 0, 0, dp(10));
        hdSection.addView(tvHoangDaoLabel);

        for (int r = 0; r < 2; r++) {
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                TextView chip = makeText(12, true, true);
                chip.setGravity(Gravity.CENTER);
                chip.setSingleLine(true);
                chip.setEllipsize(TextUtils.TruncateAt.END);
                chip.setPadding(dp(8), dp(8), dp(8), dp(8));
                hoangDaoChips[idx] = chip;

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c < 2) {
                    lp.rightMargin = dp(8);
                }
                chipRow.addView(chip, lp);
            }
            LinearLayout.LayoutParams crLp = matchWrap();
            if (r == 1) {
                crLp.topMargin = dp(8);
            }
            hdSection.addView(chipRow, crLp);
        }
        contentColumn.addView(hdSection, matchWrap());

        divAfterHoangDao = makeHairline(true);
        contentColumn.addView(divAfterHoangDao, matchWrap());

        // --- 6. Notes / To-Do Ledger (flat inline composer + hairline rows) ---
        LinearLayout notesHeader = new LinearLayout(this);
        notesHeader.setOrientation(LinearLayout.HORIZONTAL);
        notesHeader.setGravity(Gravity.CENTER_VERTICAL);
        notesHeader.setPadding(0, dp(18), 0, dp(10));

        tvNotesTitle = makeText(16, true, true);
        notesHeader.addView(tvNotesTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvNotesCount = makeText(12, false, true);
        notesHeader.addView(tvNotesCount);
        contentColumn.addView(notesHeader, matchWrap());

        // Inline input + 48x48dp add button
        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(Gravity.CENTER_VERTICAL);

        etNoteInput = new EditText(this);
        etNoteInput.setHint("Thêm ghi chú cho ngày này");
        etNoteInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        etNoteInput.setSingleLine(true);
        etNoteInput.setMinHeight(dp(48));
        etNoteInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etNoteInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        etNoteInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addNote();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = dp(8);
        addRow.addView(etNoteInput, etLp);

        btnAddWrap = new FrameLayout(this);
        ivAddIcon = new ImageView(this);
        ivAddIcon.setImageResource(R.drawable.ic_plus);
        FrameLayout.LayoutParams addIconLp = new FrameLayout.LayoutParams(dp(20), dp(20));
        addIconLp.gravity = Gravity.CENTER;
        btnAddWrap.addView(ivAddIcon, addIconLp);
        btnAddWrap.setContentDescription("Thêm ghi chú");
        btnAddWrap.setOnClickListener(v -> addNote());
        addRow.addView(btnAddWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));
        contentColumn.addView(addRow, matchWrap());

        // Reminder controls (bell toggle + time picker, both >= 48dp touch height)
        LinearLayout remindRow = new LinearLayout(this);
        remindRow.setOrientation(LinearLayout.HORIZONTAL);
        remindRow.setGravity(Gravity.CENTER_VERTICAL);
        remindRow.setPadding(0, dp(8), 0, dp(10));

        btnBellToggle = new LinearLayout(this);
        btnBellToggle.setOrientation(LinearLayout.HORIZONTAL);
        btnBellToggle.setGravity(Gravity.CENTER);
        btnBellToggle.setPadding(dp(12), 0, dp(14), 0);
        ivBellIcon = new ImageView(this);
        LinearLayout.LayoutParams bellIconLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        bellIconLp.rightMargin = dp(6);
        btnBellToggle.addView(ivBellIcon, bellIconLp);
        tvBellLabel = makeText(12, true, false);
        btnBellToggle.addView(tvBellLabel);
        btnBellToggle.setOnClickListener(v -> {
            draftRemindEnabled = !draftRemindEnabled;
            updateDraftReminderUi();
        });
        LinearLayout.LayoutParams bellLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        bellLp.rightMargin = dp(8);
        remindRow.addView(btnBellToggle, bellLp);

        btnTimePill = new LinearLayout(this);
        btnTimePill.setOrientation(LinearLayout.HORIZONTAL);
        btnTimePill.setGravity(Gravity.CENTER);
        btnTimePill.setPadding(dp(12), 0, dp(14), 0);
        ivClockIcon = new ImageView(this);
        ivClockIcon.setImageResource(R.drawable.ic_clock);
        LinearLayout.LayoutParams clkLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        clkLp.rightMargin = dp(6);
        btnTimePill.addView(ivClockIcon, clkLp);
        tvTimeLabel = makeText(12, true, true);
        btnTimePill.addView(tvTimeLabel);
        btnTimePill.setContentDescription("Chọn giờ nhắc thông báo");
        btnTimePill.setOnClickListener(v -> pickReminderTime());
        remindRow.addView(btnTimePill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));

        contentColumn.addView(remindRow, matchWrap());

        notesListContainer = new LinearLayout(this);
        notesListContainer.setOrientation(LinearLayout.VERTICAL);
        contentColumn.addView(notesListContainer, matchWrap());

        // --- 7. Subtle Footer (version + manual update check) ---
        divAfterNotes = makeHairline(true);
        LinearLayout.LayoutParams divFooterLp = matchWrap();
        divFooterLp.topMargin = dp(18);
        contentColumn.addView(divAfterNotes, divFooterLp);

        tvFooterVersion = makeText(12, false, true);
        tvFooterVersion.setGravity(Gravity.CENTER);
        tvFooterVersion.setMinHeight(dp(48));
        tvFooterVersion.setText("Phiên bản " + UpdateChecker.getCurrentVersion(this) + "   Kiểm tra cập nhật");
        tvFooterVersion.setContentDescription("Phiên bản " + UpdateChecker.getCurrentVersion(this)
                + ", chạm để kiểm tra cập nhật");
        tvFooterVersion.setOnClickListener(v -> {
            Toast.makeText(this, "Đang kiểm tra bản cập nhật…", Toast.LENGTH_SHORT).show();
            checkForUpdates(true);
        });
        contentColumn.addView(tvFooterVersion, matchWrap());

        setContentView(rootLayout);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (gridBox != null) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    gridBox.getLocationOnScreen(gridLoc);
                    float x = ev.getRawX();
                    float y = ev.getRawY();
                    swipeInGrid = x >= gridLoc[0] && x <= gridLoc[0] + gridBox.getWidth()
                            && y >= gridLoc[1] && y <= gridLoc[1] + gridBox.getHeight();
                    swipeStartX = x;
                    swipeStartY = y;
                    break;
                case MotionEvent.ACTION_UP:
                    if (swipeInGrid) {
                        swipeInGrid = false;
                        float dx = ev.getRawX() - swipeStartX;
                        float dy = ev.getRawY() - swipeStartY;
                        if (Math.abs(dx) > dp(64) && Math.abs(dx) > Math.abs(dy) * 1.8f) {
                            MotionEvent cancel = MotionEvent.obtain(ev);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);
                            cancel.recycle();
                            shiftMonth(dx < 0 ? 1 : -1);
                            return true;
                        }
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                    swipeInGrid = false;
                    break;
                default:
                    break;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void onCellClicked(int idx) {
        CellHolder h = cells[idx];
        if (h.day <= 0) {
            return;
        }
        boolean dateChanged = (h.day != selDay || h.month != selMonth || h.year != selYear);
        selDay = h.day;
        selMonth = h.month;
        selYear = h.year;
        if (!h.inCurrentMonth) {
            viewMonth = h.month;
            viewYear = h.year;
        }
        renderAll(dateChanged);
    }

    private void shiftMonth(int delta) {
        int m = viewMonth + delta;
        int y = viewYear;
        if (m < 1) {
            m = 12;
            y -= 1;
        } else if (m > 12) {
            m = 1;
            y += 1;
        }
        if (y < LunarCalendar.MIN_YEAR || y > LunarCalendar.MAX_YEAR) {
            return;
        }
        viewMonth = m;
        viewYear = y;
        renderMonthHeaderAndGrid();
    }

    private void jumpToToday() {
        refreshToday();
        boolean dateChanged = (todayDay != selDay || todayMonth != selMonth || todayYear != selYear);
        selDay = todayDay;
        selMonth = todayMonth;
        selYear = todayYear;
        viewMonth = todayMonth;
        viewYear = todayYear;
        renderAll(dateChanged);
    }

    private void toggleTheme() {
        darkMode = !darkMode;
        Prefs.setDarkMode(this, darkMode);
        palette = ThemePalette.of(darkMode);
        applyTheme();
        renderAll(false);
        LunarWidgetProvider.updateAll(this);
    }

    private void pickReminderTime() {
        int dialogTheme = darkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        TimePickerDialog dlg = new TimePickerDialog(
                this,
                dialogTheme,
                (picker, hourOfDay, minute) -> {
                    draftHour = hourOfDay;
                    draftMinute = minute;
                    draftRemindEnabled = true;
                    updateDraftReminderUi();
                },
                draftHour,
                draftMinute,
                true
        );
        dlg.show();
    }

    private void addNote() {
        String raw = etNoteInput.getText().toString();
        String title;
        try {
            title = NoteValidation.normalizeTitle(raw);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }
        String dateKey = NoteValidation.formatDateKey(selDay, selMonth, selYear);
        long id = NotesDb.get(this).insert(dateKey, title, draftRemindEnabled, draftHour, draftMinute);
        NoteItem saved = NotesDb.get(this).getById(id);
        if (saved != null && saved.remindEnabled) {
            ReminderScheduler.scheduleNote(this, saved);
            maybeRequestNotificationPermission();
        }
        etNoteInput.setText("");
        hideKeyboard();
        renderMonthHeaderAndGrid();
        renderNotes();
        LunarWidgetProvider.updateAll(this);
    }

    private void maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIFICATIONS);
            }
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && etNoteInput != null) {
            imm.hideSoftInputFromWindow(etNoteInput.getWindowToken(), 0);
        }
    }

    private void checkForUpdates(boolean manual) {
        UpdateChecker.checkAsync(this, manual, (info, error) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (info != null) {
                availableUpdate = info;
                tvUpdateBanner.setText("Có bản cập nhật " + info.tagName + "   Chạm để cài");
                updateBanner.setVisibility(View.VISIBLE);
                String skipped = Prefs.getSkippedVersion(this);
                if (manual || !info.tagName.equals(skipped)) {
                    UpdateChecker.showUpdateDialog(this, info, darkMode);
                }
            } else if (manual) {
                if (error != null) {
                    Toast.makeText(this, "Không kiểm tra được cập nhật: " + error, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Đang ở phiên bản mới nhất (v"
                            + UpdateChecker.getCurrentVersion(this) + ")", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void applyTheme() {
        ThemePalette p = palette;
        rootLayout.setBackgroundColor(p.background);
        scrollView.setBackgroundColor(p.background);

        Window win = getWindow();
        win.setStatusBarColor(p.background);
        win.setNavigationBarColor(p.background);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = win.getInsetsController();
            if (ctrl != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctrl.setSystemBarsAppearance(darkMode ? 0 : mask, mask);
            }
        } else {
            int flags = win.getDecorView().getSystemUiVisibility();
            if (darkMode) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            win.getDecorView().setSystemUiVisibility(flags);
        }

        tvMonthTitle.setTextColor(p.textPrimary);
        tvMonthLunarRange.setTextColor(p.textSecondary);

        btnToday.setTextColor(p.textPrimary);
        btnToday.setBackground(rippleRect(p.surface, p.border, 1, 24, p.ripple));

        ivThemeIcon.setImageResource(darkMode ? R.drawable.ic_sun : R.drawable.ic_moon);
        ivThemeIcon.setColorFilter(p.accentText);
        btnThemeWrap.setContentDescription(darkMode ? "Chuyển sang giao diện sáng" : "Chuyển sang giao diện tối");
        btnThemeWrap.setBackground(rippleRect(p.accentBg, p.accentBg, 0, 24,
                darkMode ? 0xFFD0D0D0 : 0xFF333333));

        updateBanner.setBackground(rippleRect(p.accentBg, p.accentBg, 0, 12,
                darkMode ? 0xFFD0D0D0 : 0xFF333333));
        ivUpdateIcon.setColorFilter(p.accentText);
        tvUpdateBanner.setTextColor(p.accentText);

        divAfterHeader.setBackgroundColor(p.border);
        divAfterGrid.setBackgroundColor(p.border);
        divAfterHero.setBackgroundColor(p.border);
        ledgerRowDiv.setBackgroundColor(p.border);
        ledgerColDiv1.setBackgroundColor(p.border);
        ledgerColDiv2.setBackgroundColor(p.border);
        divAfterLedger.setBackgroundColor(p.border);
        divAfterHoangDao.setBackgroundColor(p.border);
        divAfterNotes.setBackgroundColor(p.border);

        ivPrevIcon.setColorFilter(p.textPrimary);
        btnPrevWrap.setBackground(rippleRect(p.background, p.background, 0, 24, p.ripple));
        ivNextIcon.setColorFilter(p.textPrimary);
        btnNextWrap.setBackground(rippleRect(p.background, p.background, 0, 24, p.ripple));

        for (int i = 0; i < 7; i++) {
            weekdayHeaders[i].setTextColor(i == 6 ? p.textPrimary : p.textMuted);
        }

        tvDetailLunarDay.setTextColor(p.textPrimary);
        tvDetailLunarTitle.setTextColor(p.textPrimary);
        tvDetailSolar.setTextColor(p.textSecondary);
        tvDetailTodayBadge.setTextColor(p.textPrimary);
        tvDetailTodayBadge.setBackground(roundedRect(p.surface, p.border, 1, 99));
        tvDetailLunarBadge.setTextColor(p.accentText);
        tvDetailLunarBadge.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 99));

        tvCanChiDayLabel.setTextColor(p.textMuted);
        tvCanChiDayVal.setTextColor(p.textPrimary);
        tvCanChiMonthLabel.setTextColor(p.textMuted);
        tvCanChiMonthVal.setTextColor(p.textPrimary);
        tvTietKhiLabel.setTextColor(p.textMuted);
        tvTietKhiVal.setTextColor(p.textPrimary);
        tvHourTyLabel.setTextColor(p.textMuted);
        tvHourTyVal.setTextColor(p.textPrimary);

        tvHoangDaoLabel.setTextColor(p.textMuted);
        for (int i = 0; i < hoangDaoChips.length; i++) {
            hoangDaoChips[i].setTextColor(p.textPrimary);
            hoangDaoChips[i].setBackground(roundedRect(p.surface, p.border, 1, 10));
        }

        tvNotesTitle.setTextColor(p.textPrimary);
        tvNotesCount.setTextColor(p.textMuted);
        etNoteInput.setTextColor(p.textPrimary);
        etNoteInput.setHintTextColor(p.textMuted);
        etNoteInput.setBackground(roundedRect(p.surface, p.border, 1, 12));

        ivAddIcon.setColorFilter(p.accentText);
        btnAddWrap.setBackground(rippleRect(p.accentBg, p.accentBg, 0, 12,
                darkMode ? 0xFFD0D0D0 : 0xFF333333));

        tvFooterVersion.setTextColor(p.textMuted);
        tvFooterVersion.setBackground(rippleRect(p.background, p.background, 0, 12, p.ripple));

        updateDraftReminderUi();
    }

    private void updateDraftReminderUi() {
        ThemePalette p = palette;
        if (draftRemindEnabled) {
            ivBellIcon.setImageResource(R.drawable.ic_bell);
            ivBellIcon.setColorFilter(p.accentText);
            tvBellLabel.setText("Nhắc lịch");
            tvBellLabel.setTextColor(p.accentText);
            btnBellToggle.setBackground(rippleRect(p.accentBg, p.accentBg, 0, 24,
                    darkMode ? 0xFFD0D0D0 : 0xFF333333));
            btnTimePill.setAlpha(1.0f);
        } else {
            ivBellIcon.setImageResource(R.drawable.ic_bell_off);
            ivBellIcon.setColorFilter(p.textSecondary);
            tvBellLabel.setText("Tắt nhắc");
            tvBellLabel.setTextColor(p.textSecondary);
            btnBellToggle.setBackground(rippleRect(p.surface, p.border, 1, 24, p.ripple));
            btnTimePill.setAlpha(0.55f);
        }
        ivClockIcon.setColorFilter(p.textPrimary);
        tvTimeLabel.setText(NoteValidation.formatTime(draftHour, draftMinute));
        tvTimeLabel.setTextColor(p.textPrimary);
        btnTimePill.setBackground(rippleRect(p.surface, p.border, 1, 24, p.ripple));
    }

    private void renderAll(boolean animateHero) {
        renderMonthHeaderAndGrid();
        renderSelectedDetail(animateHero);
        renderNotes();
    }

    private void renderMonthHeaderAndGrid() {
        ThemePalette p = palette;
        tvMonthTitle.setText("Tháng " + viewMonth + " " + viewYear);

        int daysInMonth = LunarCalendar.daysInSolarMonth(viewMonth, viewYear);
        LunarDate firstLunar = LunarCalendar.getLunarDate(1, viewMonth, viewYear);
        LunarDate lastLunar = LunarCalendar.getLunarDate(daysInMonth, viewMonth, viewYear);
        String range;
        if (firstLunar.lunarMonth == lastLunar.lunarMonth && firstLunar.leapMonth == lastLunar.leapMonth) {
            range = "Tháng " + firstLunar.lunarMonth + (firstLunar.leapMonth ? " nhuận" : "")
                    + " âm, năm " + LunarCalendar.getYearCanChi(firstLunar.lunarYear);
        } else {
            range = "Tháng " + firstLunar.lunarMonth + (firstLunar.leapMonth ? "N" : "")
                    + "–" + lastLunar.lunarMonth + (lastLunar.leapMonth ? "N" : "")
                    + " âm, năm " + LunarCalendar.getYearCanChi(lastLunar.lunarYear);
        }
        tvMonthLunarRange.setText(range);

        int prevMonth = viewMonth == 1 ? 12 : viewMonth - 1;
        int prevYear = viewMonth == 1 ? viewYear - 1 : viewYear;
        int daysInPrev = prevYear >= LunarCalendar.MIN_YEAR
                ? LunarCalendar.daysInSolarMonth(prevMonth, prevYear) : 31;

        int nextMonth = viewMonth == 12 ? 1 : viewMonth + 1;
        int nextYear = viewMonth == 12 ? viewYear + 1 : viewYear;

        int firstWeekday = LunarCalendar.getWeekdayIndex(firstLunar.jd);
        Set<Integer> noteDays = NotesDb.get(this).getDaysWithNotes(viewYear, viewMonth);

        for (int i = 0; i < 42; i++) {
            CellHolder h = cells[i];
            int dayOffset = i - firstWeekday;
            int d;
            int m;
            int y;
            boolean inMonth;
            if (dayOffset < 0) {
                d = daysInPrev + dayOffset + 1;
                m = prevMonth;
                y = prevYear;
                inMonth = false;
            } else if (dayOffset >= daysInMonth) {
                d = dayOffset - daysInMonth + 1;
                m = nextMonth;
                y = nextYear;
                inMonth = false;
            } else {
                d = dayOffset + 1;
                m = viewMonth;
                y = viewYear;
                inMonth = true;
            }
            h.day = d;
            h.month = m;
            h.year = y;
            h.inCurrentMonth = inMonth;

            if (y < LunarCalendar.MIN_YEAR || y > LunarCalendar.MAX_YEAR) {
                h.solar.setText("");
                h.lunar.setText("");
                h.specialMark.setVisibility(View.INVISIBLE);
                h.dot.setVisibility(View.INVISIBLE);
                h.root.setBackground(null);
                h.root.setContentDescription("");
                continue;
            }

            LunarDate ld = LunarCalendar.getLunarDate(d, m, y);
            boolean isSelected = (d == selDay && m == selMonth && y == selYear);
            boolean isToday = (d == todayDay && m == todayMonth && y == todayYear);
            boolean isSpecialLunar = ld.isMung1() || ld.isRam();
            boolean hasNote = inMonth && noteDays.contains(d);

            h.solar.setText(String.valueOf(d));
            h.lunar.setText(ld.shortLabel());

            if (isSelected) {
                h.root.setBackground(rippleRect(p.accentBg, p.accentBg, 0, 14,
                        darkMode ? 0xFFD0D0D0 : 0xFF333333));
                h.solar.setTextColor(p.accentText);
                h.lunar.setTextColor(p.accentText);
                h.lunar.setTypeface(null, isSpecialLunar ? Typeface.BOLD : Typeface.NORMAL);
            } else if (isToday) {
                h.root.setBackground(rippleRect(p.background, p.textPrimary, 1, 14, p.ripple));
                h.solar.setTextColor(p.textPrimary);
                h.lunar.setTextColor(isSpecialLunar ? p.textPrimary : p.textSecondary);
                h.lunar.setTypeface(null, isSpecialLunar ? Typeface.BOLD : Typeface.NORMAL);
            } else {
                h.root.setBackground(rippleRect(p.background, p.background, 0, 14, p.ripple));
                if (inMonth) {
                    h.solar.setTextColor(p.textPrimary);
                    h.lunar.setTextColor(isSpecialLunar ? p.textPrimary : p.textMuted);
                    h.lunar.setTypeface(null, isSpecialLunar ? Typeface.BOLD : Typeface.NORMAL);
                } else {
                    h.solar.setTextColor(p.textDisabled);
                    h.lunar.setTextColor(p.textDisabled);
                    h.lunar.setTypeface(null, Typeface.NORMAL);
                }
            }

            // Subtle non-color hairline bar beneath Mung 1 / Ram numerals
            if (isSpecialLunar && inMonth) {
                h.specialMark.setVisibility(View.VISIBLE);
                h.specialMark.setBackgroundColor(isSelected ? p.accentText : p.textPrimary);
            } else {
                h.specialMark.setVisibility(View.INVISIBLE);
            }

            if (hasNote) {
                h.dot.setVisibility(View.VISIBLE);
                h.dot.setBackground(circle(isSelected ? p.accentText : p.textPrimary));
            } else {
                h.dot.setVisibility(View.INVISIBLE);
            }

            StringBuilder desc = new StringBuilder();
            desc.append(ld.weekdayName()).append(" ngày ").append(d).append(" tháng ").append(m)
                    .append(", âm lịch ").append(ld.lunarDay).append(" tháng ").append(ld.lunarMonth);
            if (ld.leapMonth) desc.append(" nhuận");
            if (isToday) desc.append(", hôm nay");
            if (ld.isMung1()) desc.append(", mùng một");
            else if (ld.isRam()) desc.append(", ngày rằm");
            if (hasNote) desc.append(", có ghi chú");
            h.root.setContentDescription(desc.toString());
            h.root.setSelected(isSelected);
        }
    }

    private void renderSelectedDetail(boolean animate) {
        LunarDate ld = LunarCalendar.getLunarDate(selDay, selMonth, selYear);
        boolean isToday = (selDay == todayDay && selMonth == todayMonth && selYear == todayYear);

        tvDetailLunarDay.setText(pad2(ld.lunarDay));
        tvDetailLunarTitle.setText(ld.monthText() + ", năm " + LunarCalendar.getYearCanChi(ld.lunarYear));
        tvDetailSolar.setText(ld.weekdayName() + ", " + pad2(selDay) + "/" + pad2(selMonth) + "/" + selYear);

        tvDetailTodayBadge.setVisibility(isToday ? View.VISIBLE : View.GONE);
        boolean hasLunarBadge = ld.isMung1() || ld.isRam() || ld.leapMonth;
        if (ld.isMung1()) {
            tvDetailLunarBadge.setText("Mùng 1");
            tvDetailLunarBadge.setVisibility(View.VISIBLE);
        } else if (ld.isRam()) {
            tvDetailLunarBadge.setText("Rằm");
            tvDetailLunarBadge.setVisibility(View.VISIBLE);
        } else if (ld.leapMonth) {
            tvDetailLunarBadge.setText("Tháng nhuận");
            tvDetailLunarBadge.setVisibility(View.VISIBLE);
        } else {
            tvDetailLunarBadge.setVisibility(View.GONE);
        }
        heroBadgeRow.setVisibility((isToday || hasLunarBadge) ? View.VISIBLE : View.GONE);

        tvCanChiDayVal.setText(LunarCalendar.getDayCanChi(ld.jd));
        tvCanChiMonthVal.setText(LunarCalendar.getMonthCanChi(ld.lunarMonth, ld.lunarYear));
        tvTietKhiVal.setText(LunarCalendar.getTietKhi(ld.jd));
        tvHourTyVal.setText(LunarCalendar.getHourTyCanChi(ld.jd));

        String[] chips = LunarCalendar.getHoangDaoChipLabels(ld.jd);
        for (int i = 0; i < hoangDaoChips.length && i < chips.length; i++) {
            hoangDaoChips[i].setText(chips[i]);
        }

        if (animate && animationsEnabled()) {
            tvDetailLunarDay.setAlpha(0.35f);
            tvDetailLunarDay.setTranslationY(dp(4));
            tvDetailLunarDay.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(150)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private boolean animationsEnabled() {
        try {
            return Settings.Global.getFloat(
                    getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    private void renderNotes() {
        ThemePalette p = palette;
        String dateKey = NoteValidation.formatDateKey(selDay, selMonth, selYear);
        tvNotesTitle.setText("Ghi chú " + pad2(selDay) + "/" + pad2(selMonth));
        List<NoteItem> items = NotesDb.get(this).getForDate(dateKey);

        int pending = 0;
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).done) {
                pending++;
            }
        }
        if (items.isEmpty()) {
            tvNotesCount.setText("");
        } else if (pending == 0) {
            tvNotesCount.setText("Đã xong hết");
        } else {
            tvNotesCount.setText(pending + " việc chưa xong");
        }

        notesListContainer.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = makeText(13, false, false);
            empty.setText("Chưa có việc cần làm cho ngày này.");
            empty.setTextColor(p.textMuted);
            empty.setPadding(0, dp(8), 0, dp(6));
            notesListContainer.addView(empty);
            return;
        }

        for (int i = 0; i < items.size(); i++) {
            final NoteItem item = items.get(i);

            if (i > 0) {
                View sep = makeHairline(true);
                sep.setBackgroundColor(p.border);
                notesListContainer.addView(sep, matchWrap());
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(56));
            row.setPadding(0, dp(4), 0, dp(4));

            // 48x48dp touch target wrapping crisp 22x22dp checkbox
            FrameLayout checkWrap = new FrameLayout(this);
            FrameLayout checkBox = new FrameLayout(this);
            if (item.done) {
                checkBox.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 6));
                ImageView ivChk = new ImageView(this);
                ivChk.setImageResource(R.drawable.ic_check);
                ivChk.setColorFilter(p.accentText);
                FrameLayout.LayoutParams ciLp = new FrameLayout.LayoutParams(dp(14), dp(14));
                ciLp.gravity = Gravity.CENTER;
                checkBox.addView(ivChk, ciLp);
            } else {
                checkBox.setBackground(roundedRect(p.background, p.textSecondary, 1.5f, 6));
            }
            FrameLayout.LayoutParams cbLp = new FrameLayout.LayoutParams(dp(22), dp(22));
            cbLp.gravity = Gravity.CENTER;
            checkWrap.addView(checkBox, cbLp);
            checkWrap.setBackground(rippleRect(p.background, p.background, 0, 24, p.ripple));
            checkWrap.setContentDescription((item.done ? "Bỏ đánh dấu hoàn thành: " : "Đánh dấu hoàn thành: ") + item.title);
            row.addView(checkWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setPadding(dp(4), dp(8), dp(8), dp(8));
            TextView tvTitle = makeText(14, !item.done, false);
            tvTitle.setText(item.title);
            tvTitle.setTextColor(item.done ? p.textMuted : p.textPrimary);
            if (item.done) {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            textCol.addView(tvTitle);

            if (item.remindEnabled) {
                TextView tvTime = makeText(12, false, true);
                tvTime.setText("Nhắc lúc " + NoteValidation.formatTime(item.remindHour, item.remindMinute));
                tvTime.setTextColor(p.textMuted);
                tvTime.setPadding(0, dp(2), 0, 0);
                textCol.addView(tvTime);
            }
            textCol.setBackground(rippleRect(p.background, p.background, 0, 8, p.ripple));
            row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            View.OnClickListener toggleListener = v -> {
                boolean nextDone = !item.done;
                NotesDb.get(this).setDone(item.id, nextDone);
                if (nextDone) {
                    ReminderScheduler.cancelNote(this, item.id);
                } else if (item.remindEnabled) {
                    NoteItem updated = NotesDb.get(this).getById(item.id);
                    ReminderScheduler.scheduleNote(this, updated);
                }
                renderNotes();
                LunarWidgetProvider.updateAll(this);
            };
            checkWrap.setOnClickListener(toggleListener);
            textCol.setOnClickListener(toggleListener);

            FrameLayout delWrap = makeIconButton(R.drawable.ic_close, "Xóa ghi chú: " + item.title, v -> {
                ReminderScheduler.cancelNote(this, item.id);
                NotesDb.get(this).delete(item.id);
                renderMonthHeaderAndGrid();
                renderNotes();
                LunarWidgetProvider.updateAll(this);
            });
            ((ImageView) delWrap.getChildAt(0)).setColorFilter(p.textMuted);
            delWrap.setBackground(rippleRect(p.background, p.background, 0, 24, p.ripple));
            row.addView(delWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));

            notesListContainer.addView(row, matchWrap());
        }
    }

    // --- Minimal view factories ---

    private TextView makeText(float sp, boolean bold, boolean tabularNums) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) {
            tv.setTypeface(null, Typeface.BOLD);
        }
        if (tabularNums) {
            tv.setFontFeatureSettings("tnum");
        }
        return tv;
    }

    private TextView makeStatusTag(String text) {
        TextView tv = makeText(11, true, false);
        tv.setText(text);
        tv.setPadding(dp(9), dp(3), dp(9), dp(3));
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private FrameLayout makeIconButton(int iconRes, String contentDesc, View.OnClickListener listener) {
        FrameLayout wrap = new FrameLayout(this);
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(18), dp(18));
        lp.gravity = Gravity.CENTER;
        wrap.addView(iv, lp);
        wrap.setContentDescription(contentDesc);
        wrap.setOnClickListener(listener);
        return wrap;
    }

    private LinearLayout makeLedgerCell(TextView label, TextView value, boolean padStart) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(padStart ? dp(14) : 0, dp(12), padStart ? 0 : dp(14), dp(12));
        label.setPadding(0, 0, 0, dp(3));
        cell.addView(label);
        cell.addView(value);
        return cell;
    }

    private View makeHairline(boolean horizontal) {
        View v = new View(this);
        if (horizontal) {
            v.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        }
        return v;
    }

    private Drawable rippleRect(int fill, int stroke, float strokeDp, float radiusDp, int rippleColor) {
        GradientDrawable content = roundedRect(fill, stroke, strokeDp, radiusDp);
        GradientDrawable mask = roundedRect(0xFFFFFFFF, 0xFFFFFFFF, 0, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private GradientDrawable roundedRect(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0f) {
            gd.setStroke(Math.max(1, dp(strokeDp)), stroke);
        }
        return gd;
    }

    private GradientDrawable circle(int fill) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(fill);
        return gd;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private static String pad2(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }
}
