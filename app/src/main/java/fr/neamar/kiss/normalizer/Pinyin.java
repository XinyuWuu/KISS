package fr.neamar.kiss.normalizer;

import android.icu.text.Transliterator;
import android.os.Build;
import android.text.Spannable;
import android.util.SparseArray;
import android.view.inputmethod.BaseInputConnection;

import androidx.annotation.Nullable;

/**
 * Pinyin (toneless, lower case) of single Chinese characters, so names written in Chinese can be
 * searched by pinyin, and by initials through fuzzy matching ("wx" finds 微信).
 */
public final class Pinyin {
    private static final SparseArray<String> CACHE = new SparseArray<>();
    private static Transliterator transliterator;
    private static boolean unavailable;

    private Pinyin() {
    }

    /**
     * The search text of a field: inside the text a keyboard is still composing, the syllable
     * separators of pinyin keyboards (q'q, ni hao) are left out, so typing "qq" still finds QQ.
     */
    public static String searchText(CharSequence text) {
        int start = -1;
        int end = -1;
        if (text instanceof Spannable spannable) {
            start = BaseInputConnection.getComposingSpanStart(spannable);
            end = BaseInputConnection.getComposingSpanEnd(spannable);
        }
        if (start < 0 || end <= start) {
            return text.toString();
        }
        StringBuilder search = new StringBuilder(text.length()).append(text, 0, start);
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (c != '\'' && c != '\u2019' && !Character.isWhitespace(c)) {
                search.append(c);
            }
        }
        return search.append(text, end, text.length()).toString();
    }

    /**
     * The text with every Han character spelled in pinyin, other characters kept; null when no
     * character has a reading. A sort key that puts Chinese names among Latin ones.
     */
    @Nullable
    public static String spell(CharSequence text) {
        StringBuilder spelled = null;
        for (int i = 0; i < text.length(); ) {
            int codepoint = Character.codePointAt(text, i);
            String reading = isHan(codepoint) ? of(codepoint) : null;
            if (reading != null) {
                if (spelled == null) {
                    spelled = new StringBuilder(text.length() * 4).append(text, 0, i);
                }
                spelled.append(reading);
            } else if (spelled != null) {
                spelled.appendCodePoint(codepoint);
            }
            i += Character.charCount(codepoint);
        }
        return spelled == null ? null : spelled.toString();
    }

    static boolean isHan(int codepoint) {
        return Character.UnicodeScript.of(codepoint) == Character.UnicodeScript.HAN;
    }

    /**
     * @return pinyin of the character, or null when it has none
     */
    @Nullable
    static synchronized String of(int codepoint) {
        String cached = CACHE.get(codepoint);
        if (cached != null) {
            return cached.isEmpty() ? null : cached;
        }
        if (unavailable || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return null;
        }
        if (transliterator == null) {
            try {
                transliterator = Transliterator.getInstance("Han-Latin; Latin-ASCII; Lower");
            } catch (IllegalArgumentException e) {
                unavailable = true;
                return null;
            }
        }
        String result = transliterator.transliterate(new String(Character.toChars(codepoint))).trim();
        // Keep plain letters only; characters without a reading come back unchanged.
        boolean letters = !result.isEmpty();
        for (int k = 0; k < result.length() && letters; k++) {
            char c = result.charAt(k);
            letters = c >= 'a' && c <= 'z';
        }
        CACHE.put(codepoint, letters ? result : "");
        return letters ? result : null;
    }
}
