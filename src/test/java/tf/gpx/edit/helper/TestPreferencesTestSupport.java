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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Guard of the tests that clear the preferences - final review of plan 1: only the node of the tests may be cleared,
 * never the real one of the user or the one of onlineTest with its API keys.
 */
public class TestPreferencesTestSupport {
    @Test
    public void testNodesMayBeCleared() {
        Assertions.assertTrue(PreferencesTestSupport.isClearableTestNode("/tf/gpx/edit/test"));
        Assertions.assertTrue(PreferencesTestSupport.isClearableTestNode("/tf/gpx/edit/test/worker1"));
    }

    @Test
    public void otherNodesMustNotBeCleared() {
        // the real settings of the user
        Assertions.assertFalse(PreferencesTestSupport.isClearableTestNode("/tf/gpx/edit/main"));
        // onlineTest: holds the API keys entered by the developer
        Assertions.assertFalse(PreferencesTestSupport.isClearableTestNode("/tf/gpx/edit/online"));
        Assertions.assertFalse(PreferencesTestSupport.isClearableTestNode("/tf/gpx/edit/testx"));
        Assertions.assertFalse(PreferencesTestSupport.isClearableTestNode("/tf/gpx/edit"));
    }
}
