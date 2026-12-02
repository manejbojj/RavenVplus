package keystrokesmod.module;

import java.util.List;

/**
 * Implemented by modules whose action delays are randomized.
 *
 * Sampling must not change the module's live timing state, so the Delay Tester
 * can inspect the distributions without affecting the next real click, place
 * or sneaking action.
 */
public interface DynamicDelay {
    /**
     * Returns one or more named delay streams for the module. Providers should
     * return a non-null list of non-null, non-empty streams.
     */
    List<DelayStream> sampleDelays(int count);
}
