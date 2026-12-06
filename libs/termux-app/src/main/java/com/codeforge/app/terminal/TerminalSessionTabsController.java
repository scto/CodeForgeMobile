package com.codeforge.app.terminal;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.codeforge.app.TermuxActivity;
import com.codeforge.app.TermuxService;
import com.codeforge.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.codeforge.shared.theme.UiColorsBridge;
import com.codeforge.terminal.TerminalSession;
import com.codeforge.termux.R;
import com.google.android.material.color.MaterialColors;

/**
 * UI3-Sitzungsleiste über dem Terminal (Schritt 2, Teil B): ein 40-dp-Tab je Sitzung, der aktive Tab mit
 * Unterstrich in der Markenfarbe und ✕, „+“ rechts öffnet eine neue Sitzung. Tippen wechselt die Sitzung,
 * langes Drücken benennt um. Der Drawer bleibt als Liste für viele Sitzungen erhalten.
 */
public final class TerminalSessionTabsController {

    private final TermuxActivity mActivity;
    private final LinearLayout mTabs;
    private final HorizontalScrollView mScroll;

    public TerminalSessionTabsController(@NonNull TermuxActivity activity) {
        mActivity = activity;
        mTabs = activity.findViewById(R.id.terminal_session_tabs);
        mScroll = activity.findViewById(R.id.terminal_session_tabs_scroll);
        View add = activity.findViewById(R.id.terminal_session_tab_add);
        if (add != null) {
            add.setOnClickListener(v -> mActivity.getTermuxTerminalSessionClient().addNewSession(false, null));
        }
    }

    /** Baut die Tabs aus der Sitzungsliste des Dienstes neu auf (wenige Sitzungen – kein Recycling nötig). */
    public void update() {
        if (mTabs == null) return;
        TermuxService service = mActivity.getTermuxService();
        mTabs.removeAllViews();
        if (service == null) return;
        TerminalSession current = mActivity.getCurrentSession();
        LayoutInflater inflater = mActivity.getLayoutInflater();
        View activeTab = null;
        int size = service.getTermuxSessionsSize();
        for (int i = 0; i < size; i++) {
            TermuxSession termuxSession = service.getTermuxSession(i);
            if (termuxSession == null) continue;
            TerminalSession session = termuxSession.getTerminalSession();
            View tab = inflater.inflate(R.layout.view_terminal_session_tab, mTabs, false);
            bindTab(tab, session, i, session == current);
            mTabs.addView(tab);
            if (session == current) activeTab = tab;
        }
        if (activeTab != null && mScroll != null) {
            final View target = activeTab;
            mScroll.post(() -> mScroll.smoothScrollTo(Math.max(0, target.getLeft() - target.getWidth()), 0));
        }
    }

    private void bindTab(View tab, TerminalSession session, int index, boolean active) {
        TextView title = tab.findViewById(R.id.session_tab_title);
        View close = tab.findViewById(R.id.session_tab_close);
        title.setText(label(session, index));
        UiColorsBridge.Colors app = UiColorsBridge.current();
        int textRole = active ? com.google.android.material.R.attr.colorOnSurface : com.google.android.material.R.attr.colorOnSurfaceVariant;
        int normal = app != null ? (active ? app.onSurface : app.onSurfaceVariant) : MaterialColors.getColor(title, textRole);
        int error = app != null ? app.error : MaterialColors.getColor(title, androidx.appcompat.R.attr.colorError);
        title.setTextColor(session.isRunning() || session.getExitStatus() == 0 ? normal : error);
        tab.setActivated(active);
        Drawable indicator = active ? ContextCompat.getDrawable(mActivity, R.drawable.cf_tab_active_indicator) : null;
        if (indicator != null && app != null) {
            indicator = indicator.mutate();
            indicator.setTint(app.primary);
        }
        tab.setForeground(indicator);
        if (close instanceof ImageView && app != null) {
            ((ImageView) close).setImageTintList(ColorStateList.valueOf(app.onSurfaceVariant));
        }
        close.setVisibility(active ? View.VISIBLE : View.GONE);
        close.setOnClickListener(v -> closeSession(session));
        tab.setOnClickListener(v -> mActivity.getTermuxTerminalSessionClient().setCurrentSession(session));
        tab.setOnLongClickListener(v -> {
            mActivity.getTermuxTerminalSessionClient().renameSession(session);
            return true;
        });
    }

    // Laufende Sitzung beenden; der Dienst meldet das Ende, danach wird sie aus der Liste entfernt.
    private void closeSession(TerminalSession session) {
        if (session.isRunning()) session.finishIfRunning();
        mActivity.getTermuxTerminalSessionClient().removeFinishedSession(session);
    }

    private static String label(TerminalSession session, int index) {
        String name = session.mSessionName;
        if (!TextUtils.isEmpty(name)) return name;
        String title = session.getTitle();
        if (!TextUtils.isEmpty(title)) return title;
        return String.valueOf(index + 1);
    }
}
