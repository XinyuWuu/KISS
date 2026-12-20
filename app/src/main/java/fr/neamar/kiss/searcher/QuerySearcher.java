package fr.neamar.kiss.searcher;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import fr.neamar.kiss.KissApplication;
import fr.neamar.kiss.MainActivity;
import fr.neamar.kiss.adapter.RecordAdapter;
import fr.neamar.kiss.db.DBHelper;
import fr.neamar.kiss.db.HistoryMode;
import fr.neamar.kiss.pojo.PhonePojo;
import fr.neamar.kiss.pojo.Pojo;
import fr.neamar.kiss.pojo.SearchPojo;

/**
 * AsyncTask retrieving data from the providers and updating the view
 *
 * @author dorvaryn
 */
public class QuerySearcher extends Searcher {
    private static volatile int MAX_RESULT_COUNT = -1;
    private final Context context;
    private final Predicate<Pojo> scope;
    private final Consumer<List<Pojo>> onResults;
    private final HistoryMode historyMode;
    private Map<String, Integer> knownIds;
    /**
     * Store user preferences
     */
    private final SharedPreferences prefs;

    public QuerySearcher(MainActivity activity, String query, boolean isRefresh) {
        this(activity, activity, query, isRefresh, null, null);
    }

    private QuerySearcher(Context context, MainActivity activity, String query, boolean isRefresh,
            Predicate<Pojo> scope, Consumer<List<Pojo>> onResults) {
        super(context, activity, query, isRefresh);
        this.context = context.getApplicationContext();
        this.scope = scope;
        this.onResults = onResults;
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        historyMode = HistoryMode.valueById(prefs.getString("history-mode", "recency"));
    }

    /** Runs the same providers, history ranking and result limit for an embedded, top-down UI. */
    public static QuerySearcher run(Context context, String query, Predicate<Pojo> scope,
            Consumer<List<Pojo>> onResults) {
        QuerySearcher task = new QuerySearcher(context, null, query, false, scope, onResults);
        task.executeOnExecutor(SEARCH_THREAD);
        return task;
    }

    @Override
    protected int getMaxResultCount() {
        if (MAX_RESULT_COUNT == -1) {
            // Convert `"number-of-search-results"` to double first before truncating to int to avoid
            // `java.lang.NumberFormatException` crashes for values larger than `Integer.MAX_VALUE`
            try {
                MAX_RESULT_COUNT = Double.valueOf(prefs.getString("number-of-search-results", "20")).intValue();
            } catch (NumberFormatException e) {
                // If, for any reason, setting is empty, return default value.
                MAX_RESULT_COUNT = DEFAULT_MAX_RESULTS;
            }
        }

        return MAX_RESULT_COUNT;
    }

    @Override
    public boolean addResults(List<? extends Pojo> pojos) {
        if (isCancelled()) return false;
        if (scope != null) {
            pojos = pojos.stream().filter(scope).collect(Collectors.toList());
            // An out-of-scope hit is not cancellation: the provider must keep looking.
            if (pojos.isEmpty()) return !isCancelled();
        }
        for (Pojo pojo : pojos) {
            if (pojo.isDisabled()) {
                // Give penalty for disabled items, these should not be preferred
                pojo.relevance -= 200;
            } else {
                // Give a boost if item was previously selected for this query.
                // Always 100 for item with highest relevance and decreasing for others.
                Integer value = knownIds.get(pojo.id);
                if (value != null) {
                    if (historyMode != HistoryMode.ALPHABETICALLY) {
                        pojo.relevance += Math.max(0, 100 - Math.max(knownIds.size() - value, 0) * 5);
                    } else {
                        pojo.relevance += 100;
                    }
                }
            }
        }

        // call super implementation to update the adapter
        return super.addResults(pojos);
    }

    /**
     * Called on the background thread
     */
    @Override
    protected Void doInBackground(Void... voids) {
        if (onResults == null && activityWeakReference.get() == null) return null;

        // Have we ever made the same query and selected something?
        knownIds = DBHelper.getHistory(context, getMaxResultCount(), historyMode, query)
                .stream()
                .collect(Collectors.toMap(historyRecord -> historyRecord.record,
                        historyRecord -> historyRecord.relevance));

        // Request results via "addResult"
        KissApplication.getApplication(context).getDataHandler().requestResults(query, this);
        return null;
    }

    @Override
    protected void onPostExecute(Void unused) {
        if (onResults == null) {
            super.onPostExecute(unused);
        } else if (!isCancelled()) {
            List<Pojo> results = takeResults();
            Collections.reverse(results);
            onResults.accept(results);
        }
    }

    @Override
    protected void afterResultsDisplayed(MainActivity activity) {
        if (!prefs.getBoolean("auto-launch-single-result", false)) {
            return;
        }
        int candidate = singleLaunchableResult(activity.adapter);
        if (candidate != -1) {
            activity.adapter.onClick(candidate, activity.searchEditText);
        }
    }

    /** Web and phone suggestions must never trigger an automatic action while typing. */
    public static int singleLaunchableResult(RecordAdapter adapter) {
        int candidate = -1;
        for (int i = 0; i < adapter.getCount(); i++) {
            Pojo pojo = adapter.getItem(i).getPojo();
            if (pojo instanceof SearchPojo || pojo instanceof PhonePojo) continue;
            if (candidate != -1) return -1;
            candidate = i;
        }
        return candidate;
    }

    public static void clearMaxResultCountCache() {
        MAX_RESULT_COUNT = -1;
    }
}
