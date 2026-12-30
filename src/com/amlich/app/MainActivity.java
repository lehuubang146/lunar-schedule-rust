package com.amlich.app;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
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
 * Single lightweight Activity for the minimalist black-and-white Vietnamese Lunar Calendar.
 * Zero AndroidX / Compose / Kotlin stdlib overhead for instant startup and smooth 60fps
 * scrolling on low-end devices.
 */
public final class MainActivity extends Activity {
    private static final int REQ_POST_NOTIFICATIONS = 101;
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

    // Reusable UI references (zero allocations on tap or month switch)
    private LinearLayout rootLayout;
    private ScrollView scrollView;
    private TextView tvMonthTitle;
    private TextView tvMonthLunarRange;
    private TextView btnToday;
    private TextView btnTheme;
    private TextView btnPrev;
    private TextView btnNext;

    private LinearLayout calendarCard;
    private LinearLayout gridBox;
    private final TextView[] weekdayHeaders = new TextView[7];
    private final CellHolder[] cells = new CellHolder[42];

    private LinearLayout detailCard;
    private TextView tvDetailSolar;
    private TextView tvDetailTodayBadge;
    private TextView tvDetailLunarBadge;
    private TextView tvDetailLunarDay;
    private TextView tvDetailLunarSub;
    private View detailDivider1;
    private View detailDivider2;
    private View detailRowDiv1;
    private View detailColDiv1;
    private View detailColDiv2;
    private TextView tvCanChiDayLabel;
    private TextView tvCanChiDayVal;
    private TextView tvCanChiMonthLabel;
    private TextView tvCanChiMonthVal;
    private TextView tvTietKhiLabel;
    private TextView tvTietKhiVal;
    private TextView tvHourTyLabel;
    private TextView tvHourTyVal;
    private TextView tvHoangDaoLabel;
    private TextView tvHoangDaoVal;

    private LinearLayout notesCard;
    private TextView tvNotesTitle;
    private TextView tvNotesCount;
    private EditText etNoteInput;
    private TextView btnTimePill;
    private TextView btnBellToggle;
    private TextView btnAddNote;
    private LinearLayout notesListContainer;

    private TextView updateBanner;
    private TextView tvFooterVersion;
    private UpdateLogic.ReleaseInfo availableUpdate;

    private static final class CellHolder {
        LinearLayout root;
        TextView solar;
        TextView lunar;
        View dot;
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
        renderAll();
        checkForUpdates(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (applyIntentDate(intent)) {
            renderAll();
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
            renderAll();
            LunarWidgetProvider.updateAll(this);
        }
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
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Handle edge-to-edge system bar and IME (keyboard) insets cleanly on API 24-37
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
        rootLayout.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(10), dp(14), dp(24));
        scrollView.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Top Bar ---
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(2), dp(2), dp(2), dp(10));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        tvMonthTitle = makeText(22, true);
        tvMonthTitle.setIncludeFontPadding(false);
        tvMonthLunarRange = makeText(12, false);
        tvMonthLunarRange.setPadding(0, dp(2), 0, 0);
        titleCol.addView(tvMonthTitle);
        titleCol.addView(tvMonthLunarRange);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnToday = makePillButton("Hôm nay", 12, true);
        btnToday.setOnClickListener(v -> jumpToToday());
        LinearLayout.LayoutParams lpToday = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpToday.rightMargin = dp(6);
        topBar.addView(btnToday, lpToday);

        btnTheme = makePillButton("Tối", 12, true);
        btnTheme.setOnClickListener(v -> toggleTheme());
        LinearLayout.LayoutParams lpTheme = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topBar.addView(btnTheme, lpTheme);

        content.addView(topBar, matchWrap());

        // --- In-App Update Banner (hidden until a newer GitHub Release is detected) ---
        updateBanner = makeText(12, true);
        updateBanner.setGravity(Gravity.CENTER);
        updateBanner.setPadding(dp(12), dp(9), dp(12), dp(9));
        updateBanner.setVisibility(View.GONE);
        updateBanner.setOnClickListener(v -> {
            if (availableUpdate != null) {
                UpdateChecker.showUpdateDialog(this, availableUpdate, darkMode);
            }
        });
        LinearLayout.LayoutParams lpBanner = matchWrap();
        lpBanner.bottomMargin = dp(10);
        content.addView(updateBanner, lpBanner);

        // --- Calendar Card ---
        calendarCard = new LinearLayout(this);
        calendarCard.setOrientation(LinearLayout.VERTICAL);
        calendarCard.setPadding(dp(10), dp(10), dp(10), dp(10));

        // Month navigation row inside calendar card
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER_VERTICAL);
        navRow.setPadding(dp(2), 0, dp(2), dp(8));

        btnPrev = makeNavButton("‹");
        btnPrev.setContentDescription("Tháng trước");
        btnPrev.setOnClickListener(v -> shiftMonth(-1));
        btnNext = makeNavButton("›");
        btnNext.setContentDescription("Tháng sau");
        btnNext.setOnClickListener(v -> shiftMonth(1));

        LinearLayout weekRow = new LinearLayout(this);
        weekRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 7; i++) {
            TextView w = makeText(11, true);
            w.setText(WEEKDAY_SHORT[i]);
            w.setGravity(Gravity.CENTER);
            weekdayHeaders[i] = w;
            weekRow.addView(w, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        navRow.addView(btnPrev, new LinearLayout.LayoutParams(dp(34), dp(30)));
        navRow.addView(weekRow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navRow.addView(btnNext, new LinearLayout.LayoutParams(dp(34), dp(30)));
        calendarCard.addView(navRow, matchWrap());

        // Fixed 6x7 recycled day cells
        gridBox = new LinearLayout(this);
        gridBox.setOrientation(LinearLayout.VERTICAL);

        for (int r = 0; r < 6; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 7; c++) {
                final int idx = r * 7 + c;
                CellHolder h = new CellHolder();
                h.root = new LinearLayout(this);
                h.root.setOrientation(LinearLayout.VERTICAL);
                h.root.setGravity(Gravity.CENTER);
                h.root.setPadding(0, dp(5), 0, dp(4));
                h.root.setMinimumHeight(dp(48));

                h.solar = makeText(15, true);
                h.solar.setGravity(Gravity.CENTER);
                h.solar.setIncludeFontPadding(false);

                h.lunar = makeText(10, false);
                h.lunar.setGravity(Gravity.CENTER);
                h.lunar.setIncludeFontPadding(false);
                h.lunar.setPadding(0, dp(1), 0, 0);

                h.dot = new View(this);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(4), dp(4));
                dotLp.topMargin = dp(2);
                dotLp.gravity = Gravity.CENTER_HORIZONTAL;

                h.root.addView(h.solar);
                h.root.addView(h.lunar);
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
        calendarCard.addView(gridBox, matchWrap());
        content.addView(calendarCard, matchWrapWithTop(0));

        // --- Selected Date Detail Card ---
        detailCard = new LinearLayout(this);
        detailCard.setOrientation(LinearLayout.VERTICAL);
        detailCard.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout detailTopRow = new LinearLayout(this);
        detailTopRow.setOrientation(LinearLayout.HORIZONTAL);
        detailTopRow.setGravity(Gravity.CENTER_VERTICAL);

        tvDetailSolar = makeText(13, true);
        detailTopRow.addView(tvDetailSolar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvDetailTodayBadge = makeMiniBadge("HÔM NAY");
        LinearLayout.LayoutParams lpTb = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTb.rightMargin = dp(6);
        detailTopRow.addView(tvDetailTodayBadge, lpTb);

        tvDetailLunarBadge = makeMiniBadge("RẰM");
        detailTopRow.addView(tvDetailLunarBadge);
        detailCard.addView(detailTopRow, matchWrap());

        LinearLayout lunarHeroRow = new LinearLayout(this);
        lunarHeroRow.setOrientation(LinearLayout.HORIZONTAL);
        lunarHeroRow.setGravity(Gravity.BOTTOM);
        lunarHeroRow.setPadding(0, dp(8), 0, dp(12));

        tvDetailLunarDay = makeText(44, true);
        tvDetailLunarDay.setIncludeFontPadding(false);
        lunarHeroRow.addView(tvDetailLunarDay);

        tvDetailLunarSub = makeText(14, false);
        tvDetailLunarSub.setPadding(dp(10), 0, 0, dp(7));
        lunarHeroRow.addView(tvDetailLunarSub, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        detailCard.addView(lunarHeroRow, matchWrap());

        detailDivider1 = makeHairline(true);
        detailCard.addView(detailDivider1, matchWrap());

        // 2x2 info grid
        LinearLayout infoRow1 = new LinearLayout(this);
        infoRow1.setOrientation(LinearLayout.HORIZONTAL);
        tvCanChiDayLabel = makeText(10, true);
        tvCanChiDayLabel.setText("NGÀY");
        tvCanChiDayVal = makeText(13, true);
        tvCanChiMonthLabel = makeText(10, true);
        tvCanChiMonthLabel.setText("THÁNG");
        tvCanChiMonthVal = makeText(13, true);
        detailColDiv1 = makeHairline(false);
        infoRow1.addView(makeInfoCell(tvCanChiDayLabel, tvCanChiDayVal),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        infoRow1.addView(detailColDiv1, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));
        infoRow1.addView(makeInfoCell(tvCanChiMonthLabel, tvCanChiMonthVal),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        detailCard.addView(infoRow1, matchWrap());

        detailRowDiv1 = makeHairline(true);
        detailCard.addView(detailRowDiv1, matchWrap());

        LinearLayout infoRow2 = new LinearLayout(this);
        infoRow2.setOrientation(LinearLayout.HORIZONTAL);
        tvTietKhiLabel = makeText(10, true);
        tvTietKhiLabel.setText("TIẾT KHÍ");
        tvTietKhiVal = makeText(13, true);
        tvHourTyLabel = makeText(10, true);
        tvHourTyLabel.setText("GIỜ TÝ");
        tvHourTyVal = makeText(13, true);
        detailColDiv2 = makeHairline(false);
        infoRow2.addView(makeInfoCell(tvTietKhiLabel, tvTietKhiVal),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        infoRow2.addView(detailColDiv2, new LinearLayout.LayoutParams(dp(1), ViewGroup.LayoutParams.MATCH_PARENT));
        infoRow2.addView(makeInfoCell(tvHourTyLabel, tvHourTyVal),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        detailCard.addView(infoRow2, matchWrap());

        detailDivider2 = makeHairline(true);
        detailCard.addView(detailDivider2, matchWrap());

        tvHoangDaoLabel = makeText(10, true);
        tvHoangDaoLabel.setText("GIỜ HOÀNG ĐẠO");
        tvHoangDaoLabel.setPadding(0, dp(10), 0, dp(4));
        tvHoangDaoVal = makeText(12, false);
        tvHoangDaoVal.setLineSpacing(dp(2), 1.0f);
        detailCard.addView(tvHoangDaoLabel);
        detailCard.addView(tvHoangDaoVal);

        content.addView(detailCard, matchWrapWithTop(12));

        // --- Notes / To-Do Card ---
        notesCard = new LinearLayout(this);
        notesCard.setOrientation(LinearLayout.VERTICAL);
        notesCard.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout notesHeader = new LinearLayout(this);
        notesHeader.setOrientation(LinearLayout.HORIZONTAL);
        notesHeader.setGravity(Gravity.CENTER_VERTICAL);
        notesHeader.setPadding(0, 0, 0, dp(10));

        tvNotesTitle = makeText(13, true);
        notesHeader.addView(tvNotesTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvNotesCount = makeText(11, false);
        notesHeader.addView(tvNotesCount);
        notesCard.addView(notesHeader, matchWrap());

        // Add note input row
        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(Gravity.CENTER_VERTICAL);

        etNoteInput = new EditText(this);
        etNoteInput.setHint("Thêm ghi chú hoặc việc cần làm…");
        etNoteInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        etNoteInput.setSingleLine(true);
        etNoteInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etNoteInput.setPadding(dp(12), dp(9), dp(12), dp(9));
        etNoteInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addNote();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = dp(6);
        addRow.addView(etNoteInput, etLp);

        btnAddNote = makeText(18, true);
        btnAddNote.setText("+");
        btnAddNote.setGravity(Gravity.CENTER);
        btnAddNote.setContentDescription("Thêm ghi chú");
        btnAddNote.setOnClickListener(v -> addNote());
        addRow.addView(btnAddNote, new LinearLayout.LayoutParams(dp(40), dp(38)));
        notesCard.addView(addRow, matchWrap());

        // Reminder control row (toggle bell + pick time)
        LinearLayout remindRow = new LinearLayout(this);
        remindRow.setOrientation(LinearLayout.HORIZONTAL);
        remindRow.setGravity(Gravity.CENTER_VERTICAL);
        remindRow.setPadding(0, dp(8), 0, dp(10));

        btnBellToggle = makePillButton("Nhắc: Bật", 11, true);
        btnBellToggle.setOnClickListener(v -> {
            draftRemindEnabled = !draftRemindEnabled;
            updateDraftReminderUi();
        });
        LinearLayout.LayoutParams bellLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bellLp.rightMargin = dp(6);
        remindRow.addView(btnBellToggle, bellLp);

        btnTimePill = makePillButton(NoteValidation.formatTime(draftHour, draftMinute), 11, true);
        btnTimePill.setOnClickListener(v -> pickReminderTime());
        remindRow.addView(btnTimePill);
        notesCard.addView(remindRow, matchWrap());

        notesListContainer = new LinearLayout(this);
        notesListContainer.setOrientation(LinearLayout.VERTICAL);
        notesCard.addView(notesListContainer, matchWrap());

        content.addView(notesCard, matchWrapWithTop(12));

        // --- Subtle Footer (version + manual update check) ---
        tvFooterVersion = makeText(11, false);
        tvFooterVersion.setGravity(Gravity.CENTER);
        tvFooterVersion.setPadding(dp(8), dp(14), dp(8), dp(4));
        tvFooterVersion.setText("v" + UpdateChecker.getCurrentVersion(this) + " · Kiểm tra cập nhật");
        tvFooterVersion.setOnClickListener(v -> {
            Toast.makeText(this, "Đang kiểm tra bản cập nhật…", Toast.LENGTH_SHORT).show();
            checkForUpdates(true);
        });
        content.addView(tvFooterVersion, matchWrap());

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
        selDay = h.day;
        selMonth = h.month;
        selYear = h.year;
        if (!h.inCurrentMonth) {
            viewMonth = h.month;
            viewYear = h.year;
        }
        renderAll();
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
        selDay = todayDay;
        selMonth = todayMonth;
        selYear = todayYear;
        viewMonth = todayMonth;
        viewYear = todayYear;
        renderAll();
    }

    private void toggleTheme() {
        darkMode = !darkMode;
        Prefs.setDarkMode(this, darkMode);
        palette = ThemePalette.of(darkMode);
        applyTheme();
        renderAll();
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
        btnToday.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 14));
        btnTheme.setText(darkMode ? "Sáng" : "Tối");
        btnTheme.setTextColor(p.accentText);
        btnTheme.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 14));

        calendarCard.setBackground(roundedRect(p.surface, p.border, 1, 16));
        btnPrev.setTextColor(p.textPrimary);
        btnPrev.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 10));
        btnNext.setTextColor(p.textPrimary);
        btnNext.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 10));

        for (int i = 0; i < 7; i++) {
            weekdayHeaders[i].setTextColor(i == 6 ? p.textPrimary : p.textMuted);
        }

        detailCard.setBackground(roundedRect(p.surface, p.border, 1, 16));
        tvDetailSolar.setTextColor(p.textSecondary);
        tvDetailTodayBadge.setTextColor(p.textPrimary);
        tvDetailTodayBadge.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 6));
        tvDetailLunarBadge.setTextColor(p.accentText);
        tvDetailLunarBadge.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 6));
        tvDetailLunarDay.setTextColor(p.textPrimary);
        tvDetailLunarSub.setTextColor(p.textSecondary);
        detailDivider1.setBackgroundColor(p.border);
        detailDivider2.setBackgroundColor(p.border);
        detailRowDiv1.setBackgroundColor(p.border);
        detailColDiv1.setBackgroundColor(p.border);
        detailColDiv2.setBackgroundColor(p.border);
        tvCanChiDayLabel.setTextColor(p.textMuted);
        tvCanChiDayVal.setTextColor(p.textPrimary);
        tvCanChiMonthLabel.setTextColor(p.textMuted);
        tvCanChiMonthVal.setTextColor(p.textPrimary);
        tvTietKhiLabel.setTextColor(p.textMuted);
        tvTietKhiVal.setTextColor(p.textPrimary);
        tvHourTyLabel.setTextColor(p.textMuted);
        tvHourTyVal.setTextColor(p.textPrimary);
        tvHoangDaoLabel.setTextColor(p.textMuted);
        tvHoangDaoVal.setTextColor(p.textPrimary);

        notesCard.setBackground(roundedRect(p.surface, p.border, 1, 16));
        tvNotesTitle.setTextColor(p.textPrimary);
        tvNotesCount.setTextColor(p.textMuted);
        etNoteInput.setTextColor(p.textPrimary);
        etNoteInput.setHintTextColor(p.textMuted);
        etNoteInput.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 10));
        btnAddNote.setTextColor(p.accentText);
        btnAddNote.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 10));
        updateBanner.setTextColor(p.accentText);
        updateBanner.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 10));
        tvFooterVersion.setTextColor(p.textMuted);
        updateDraftReminderUi();
    }

    private void checkForUpdates(boolean manual) {
        UpdateChecker.checkAsync(this, manual, (info, error) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (info != null) {
                availableUpdate = info;
                updateBanner.setText("Có bản cập nhật mới " + info.tagName + " · Chạm để cập nhật");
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

    private void updateDraftReminderUi() {
        ThemePalette p = palette;
        if (draftRemindEnabled) {
            btnBellToggle.setText("Nhắc: Bật");
            btnBellToggle.setTextColor(p.accentText);
            btnBellToggle.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 12));
            btnTimePill.setAlpha(1.0f);
        } else {
            btnBellToggle.setText("Nhắc: Tắt");
            btnBellToggle.setTextColor(p.textSecondary);
            btnBellToggle.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 12));
            btnTimePill.setAlpha(0.45f);
        }
        btnTimePill.setText(NoteValidation.formatTime(draftHour, draftMinute));
        btnTimePill.setTextColor(p.textPrimary);
        btnTimePill.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 12));
    }

    private void renderAll() {
        renderMonthHeaderAndGrid();
        renderSelectedDetail();
        renderNotes();
    }

    private void renderMonthHeaderAndGrid() {
        ThemePalette p = palette;
        tvMonthTitle.setText("Tháng " + viewMonth + " / " + viewYear);

        int daysInMonth = LunarCalendar.daysInSolarMonth(viewMonth, viewYear);
        LunarDate firstLunar = LunarCalendar.getLunarDate(1, viewMonth, viewYear);
        LunarDate lastLunar = LunarCalendar.getLunarDate(daysInMonth, viewMonth, viewYear);
        String range;
        if (firstLunar.lunarMonth == lastLunar.lunarMonth && firstLunar.leapMonth == lastLunar.leapMonth) {
            range = "Tháng " + firstLunar.lunarMonth + (firstLunar.leapMonth ? " nhuận" : "")
                    + " · " + LunarCalendar.getYearCanChi(firstLunar.lunarYear);
        } else {
            range = "Tháng " + firstLunar.lunarMonth + (firstLunar.leapMonth ? "N" : "")
                    + " – " + lastLunar.lunarMonth + (lastLunar.leapMonth ? "N" : "")
                    + " · " + LunarCalendar.getYearCanChi(lastLunar.lunarYear);
        }
        tvMonthLunarRange.setText(range);

        // Previous month trailing info
        int prevMonth = viewMonth == 1 ? 12 : viewMonth - 1;
        int prevYear = viewMonth == 1 ? viewYear - 1 : viewYear;
        int daysInPrev = prevYear >= LunarCalendar.MIN_YEAR
                ? LunarCalendar.daysInSolarMonth(prevMonth, prevYear) : 31;

        int nextMonth = viewMonth == 12 ? 1 : viewMonth + 1;
        int nextYear = viewMonth == 12 ? viewYear + 1 : viewYear;

        int firstWeekday = LunarCalendar.getWeekdayIndex(firstLunar.jd); // 0=Mon .. 6=Sun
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
                h.dot.setVisibility(View.INVISIBLE);
                h.root.setBackground(null);
                continue;
            }

            LunarDate ld = LunarCalendar.getLunarDate(d, m, y);
            boolean isSelected = (d == selDay && m == selMonth && y == selYear);
            boolean isToday = (d == todayDay && m == todayMonth && y == todayYear);
            boolean isSpecialLunar = ld.isMung1() || ld.isRam();

            h.solar.setText(String.valueOf(d));
            h.lunar.setText(ld.shortLabel());

            if (isSelected) {
                h.root.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 10));
                h.solar.setTextColor(p.accentText);
                h.lunar.setTextColor(p.accentText);
                h.lunar.setTypeface(null, isSpecialLunar ? Typeface.BOLD : Typeface.NORMAL);
            } else if (isToday) {
                h.root.setBackground(roundedRect(p.surfaceElevated, p.textPrimary, 1, 10));
                h.solar.setTextColor(p.textPrimary);
                h.lunar.setTextColor(isSpecialLunar ? p.textPrimary : p.textSecondary);
                h.lunar.setTypeface(null, isSpecialLunar ? Typeface.BOLD : Typeface.NORMAL);
            } else {
                h.root.setBackground(null);
                if (inMonth) {
                    h.solar.setTextColor(p.textPrimary);
                    h.lunar.setTextColor(isSpecialLunar ? p.textPrimary : p.textMuted);
                    h.lunar.setTypeface(null, isSpecialLunar ? Typeface.BOLD : Typeface.NORMAL);
                } else {
                    h.solar.setTextColor(p.textMuted);
                    h.lunar.setTextColor(p.textMuted);
                    h.lunar.setTypeface(null, Typeface.NORMAL);
                    h.root.setAlpha(0.42f);
                }
            }
            if (inMonth || isSelected || isToday) {
                h.root.setAlpha(1.0f);
            }

            boolean hasNote = inMonth && noteDays.contains(d);
            if (hasNote) {
                h.dot.setVisibility(View.VISIBLE);
                h.dot.setBackground(circle(isSelected ? p.accentText : p.textPrimary));
            } else {
                h.dot.setVisibility(View.INVISIBLE);
            }
        }
    }

    private void renderSelectedDetail() {
        LunarDate ld = LunarCalendar.getLunarDate(selDay, selMonth, selYear);
        boolean isToday = (selDay == todayDay && selMonth == todayMonth && selYear == todayYear);

        tvDetailSolar.setText(ld.weekdayName() + ", " + pad2(selDay) + "/" + pad2(selMonth) + "/" + selYear);
        tvDetailTodayBadge.setVisibility(isToday ? View.VISIBLE : View.GONE);

        if (ld.isMung1()) {
            tvDetailLunarBadge.setText("MÙNG 1");
            tvDetailLunarBadge.setVisibility(View.VISIBLE);
        } else if (ld.isRam()) {
            tvDetailLunarBadge.setText("RẰM");
            tvDetailLunarBadge.setVisibility(View.VISIBLE);
        } else if (ld.leapMonth) {
            tvDetailLunarBadge.setText("NHUẬN");
            tvDetailLunarBadge.setVisibility(View.VISIBLE);
        } else {
            tvDetailLunarBadge.setVisibility(View.GONE);
        }

        tvDetailLunarDay.setText(pad2(ld.lunarDay));
        tvDetailLunarSub.setText(ld.monthText() + " · Năm " + LunarCalendar.getYearCanChi(ld.lunarYear));

        tvCanChiDayVal.setText(LunarCalendar.getDayCanChi(ld.jd));
        tvCanChiMonthVal.setText(LunarCalendar.getMonthCanChi(ld.lunarMonth, ld.lunarYear));
        tvTietKhiVal.setText(LunarCalendar.getTietKhi(ld.jd));
        tvHourTyVal.setText(LunarCalendar.getHourTyCanChi(ld.jd));
        tvHoangDaoVal.setText(LunarCalendar.getHoangDaoHoursText(ld.jd));
    }

    private void renderNotes() {
        ThemePalette p = palette;
        String dateKey = NoteValidation.formatDateKey(selDay, selMonth, selYear);
        tvNotesTitle.setText("Ghi chú · " + pad2(selDay) + "/" + pad2(selMonth));
        List<NoteItem> items = NotesDb.get(this).getForDate(dateKey);

        int pending = 0;
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).done) {
                pending++;
            }
        }
        if (items.isEmpty()) {
            tvNotesCount.setText("Trống");
        } else {
            tvNotesCount.setText(pending + "/" + items.size() + " chưa xong");
        }

        notesListContainer.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = makeText(12, false);
            empty.setText("Chưa có ghi chú cho ngày này.");
            empty.setTextColor(p.textMuted);
            empty.setPadding(dp(2), dp(6), dp(2), dp(2));
            notesListContainer.addView(empty);
            return;
        }

        for (int i = 0; i < items.size(); i++) {
            final NoteItem item = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(6), dp(9));
            row.setBackground(roundedRect(p.surfaceElevated, p.border, 1, 10));

            // Monochrome square checkbox
            TextView check = new TextView(this);
            check.setGravity(Gravity.CENTER);
            check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            check.setTypeface(null, Typeface.BOLD);
            if (item.done) {
                check.setText("✓");
                check.setTextColor(p.accentText);
                check.setBackground(roundedRect(p.accentBg, p.accentBg, 0, 6));
            } else {
                check.setText("");
                check.setBackground(roundedRect(p.surface, p.textSecondary, 1, 6));
            }
            LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(dp(22), dp(22));
            checkLp.rightMargin = dp(10);
            row.addView(check, checkLp);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView tvTitle = makeText(13, !item.done);
            tvTitle.setText(item.title);
            tvTitle.setTextColor(item.done ? p.textMuted : p.textPrimary);
            if (item.done) {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            textCol.addView(tvTitle);

            if (item.remindEnabled) {
                TextView tvTime = makeText(11, false);
                tvTime.setText("Nhắc lúc " + NoteValidation.formatTime(item.remindHour, item.remindMinute));
                tvTime.setTextColor(p.textMuted);
                tvTime.setPadding(0, dp(2), 0, 0);
                textCol.addView(tvTime);
            }
            row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // Tap row or checkbox to toggle completion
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
            check.setOnClickListener(toggleListener);
            textCol.setOnClickListener(toggleListener);

            TextView btnDel = makeText(18, false);
            btnDel.setText("×");
            btnDel.setTextColor(p.textMuted);
            btnDel.setGravity(Gravity.CENTER);
            btnDel.setContentDescription("Xóa ghi chú");
            btnDel.setOnClickListener(v -> {
                ReminderScheduler.cancelNote(this, item.id);
                NotesDb.get(this).delete(item.id);
                renderMonthHeaderAndGrid();
                renderNotes();
                LunarWidgetProvider.updateAll(this);
            });
            row.addView(btnDel, new LinearLayout.LayoutParams(dp(34), dp(34)));

            LinearLayout.LayoutParams rowLp = matchWrap();
            rowLp.topMargin = i == 0 ? 0 : dp(6);
            notesListContainer.addView(row, rowLp);
        }
    }

    // --- Small view factories ---

    private TextView makeText(float sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) {
            tv.setTypeface(null, Typeface.BOLD);
        }
        return tv;
    }

    private TextView makePillButton(String text, float sp, boolean bold) {
        TextView tv = makeText(sp, bold);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(11), dp(6), dp(11), dp(6));
        return tv;
    }

    private TextView makeNavButton(String symbol) {
        TextView tv = makeText(18, true);
        tv.setText(symbol);
        tv.setGravity(Gravity.CENTER);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    private TextView makeMiniBadge(String text) {
        TextView tv = makeText(10, true);
        tv.setText(text);
        tv.setPadding(dp(7), dp(2), dp(7), dp(2));
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private LinearLayout makeInfoCell(TextView label, TextView value) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(dp(10), dp(9), dp(10), dp(9));
        label.setPadding(0, 0, 0, dp(2));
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

    private GradientDrawable roundedRect(int fill, int stroke, int strokeDp, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            gd.setStroke(dp(strokeDp), stroke);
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

    private LinearLayout.LayoutParams matchWrapWithTop(int topDp) {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(topDp);
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private static String pad2(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }
}
