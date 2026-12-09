package org.telegram.ui.Stories.recorder;

import android.app.Activity;
import android.content.Context;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import org.telegram.messenger.Utilities;
import org.telegram.ui.Cells.ShareDialogCell;
import org.telegram.ui.Stories.DialogStoriesCell;
import org.telegram.ui.Stories.StoryViewer;

/**
 * Story creation was removed from SimpleTG: the recorder UI is gone and all
 * entry points that used to open it are no-ops. Viewing stories (StoryViewer,
 * PeerStoriesView) and rendering story messages in chats are unaffected.
 * This class only preserves the API surface referenced by the remaining code
 * (lifecycle hooks, visibility checks, share-as-story callbacks).
 */
public class StoryRecorder {

    public static final int MODE_LIVE = -1;
    public static final int MODE_PHOTO = 0;
    public static final int MODE_VIDEO = 1;

    private static StoryRecorder instance;

    public StoryRecorder(Activity activity, int currentAccount) {
    }

    public static StoryRecorder getInstance(Activity activity, int currentAccount) {
        if (instance == null) {
            instance = new StoryRecorder(activity, currentAccount);
        }
        return instance;
    }

    public static void destroyInstance() {
        instance = null;
    }

    public static boolean isVisible() {
        return false;
    }

    public static CharSequence cameraBtnSpan(Context context) {
        return "";
    }

    public static void onResume() {
    }

    public static void onPause() {
    }

    public static void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
    }

    public StoryRecorder setMode(int mode) {
        return this;
    }

    public StoryRecorder selectedPeerId(long dialogId) {
        return this;
    }

    public StoryRecorder canChangePeer(boolean b) {
        return this;
    }

    public StoryRecorder closeToWhenSent(ClosingViewProvider closingSourceProvider) {
        return this;
    }

    public void open(SourceView sourceView) {
    }

    public void open(SourceView sourceView, boolean animated) {
    }

    public void openEdit(SourceView sourceView, StoryEntry entry, long time, boolean animated) {
    }

    public void openForward(SourceView sourceView, StoryEntry entry, long time, boolean animated) {
    }

    public void openRepost(SourceView sourceView, StoryEntry entry) {
    }

    public void openBot(long botId, String lang_code, SourceView sourceView) {
    }

    public void openBotEntry(long botId, String lang_code, StoryEntry entry, SourceView sourceView) {
    }

    public void setOnFullyOpenListener(Runnable listener) {
    }

    public void setOnPrepareCloseListener(Utilities.Callback4<Long, Runnable, Boolean, Long> listener) {
    }

    public void replaceSourceView(SourceView sourceView) {
    }

    public interface ClosingViewProvider {
        void preLayout(long dialogId, Runnable runnable);
        SourceView getView(long dialogId);
    }

    public interface Touchable {
        boolean onTouch(MotionEvent event);
    }

    public static class WindowView extends FrameLayout {
        public WindowView(Context context) {
            super(context);
        }
    }

    public static class SourceView {
        public static SourceView fromStoryViewer(StoryViewer storyViewer) {
            return null;
        }

        public static SourceView fromShareCell(ShareDialogCell shareDialogCell) {
            return null;
        }

        public static SourceView fromStoryCell(DialogStoriesCell.StoryCell storyCell) {
            return null;
        }
    }
}
