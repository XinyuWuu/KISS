package fr.neamar.kiss.searcher;

import androidx.fragment.app.DialogFragment;

import fr.neamar.kiss.ui.ListPopup;

public interface QueryInterface {
    default String getLaunchQuery() {
        return SearchHandler.getInstance().getLastSearchQuery();
    }

    void temporarilyDisableTranscriptMode();

    void updateTranscriptMode(int transcriptMode);

    void beforeListChange();

    void afterListChange();

    void launchOccurred();

    default Runnable launchCleanup() {
        return this::launchOccurred;
    }

    void registerPopup(ListPopup popup);

    void showDialog(DialogFragment dialog);
}
