/*
 * Copyright (c) 2014ff Thomas Feuster
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * 1. Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 * 3. The name of the author may not be used to endorse or promote products
 *    derived from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 * IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
 * OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
 * INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 * THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
 * THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package tf.gpx.edit.helper;

import org.junit.jupiter.api.Assumptions;

/**
 * Guard for tests that clear the preferences - they may only clear the node of the tests (final review of plan 1).
 */
public final class PreferencesTestSupport {
    // node of test / uiTest / uiTestScreen, set by build.gradle - uiTest adds a node per worker below it
    private static final String TEST_NODE = "/tf/gpx/edit/test";

    private PreferencesTestSupport() {
    }

    /**
     * @param absolutePath absolute path of a preferences node
     * @return true for the node of the tests and the nodes below it - never the real node or the one of onlineTest
     */
    public static boolean isClearableTestNode(final String absolutePath) {
        return TEST_NODE.equals(absolutePath) || absolutePath.startsWith(TEST_NODE + "/");
    }

    /**
     * Skips the calling test unless GPXEditor's preferences are really bound to the node of the tests - checks the
     * node the store uses, not the system property: the store reads the property only once.
     *
     * @throws org.opentest4j.TestAbortedException if the preferences are bound to another node, e.g. when started
     *         without the Gradle test tasks
     */
    public static void assumeTestNode() {
        final String node = GPXEditorPreferences.store().node().absolutePath();
        Assumptions.assumeTrue(isClearableTestNode(node),
                "test needs the preferences node " + TEST_NODE + " but has " + node + " - run it via Gradle");
    }
}
