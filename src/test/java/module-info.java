/*
 * Copyright 2024-2026 Chris de Vreeze
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/**
 * Module descriptor of yaidom4j test code.
 * <p>
 * See <a href="https://www.baeldung.com/java-modularity-unit-testing">JPMS Unit Testing</a>.
 * Also see <a href="https://github.com/tfesenko/Java-Modules-JPMS-CheatSheet">JPMS Cheat Sheet</a>.
 *
 * @author Chris de Vreeze
 */
module eu.cdevreeze.yaidom4j.test {
    requires eu.cdevreeze.yaidom4j;

    requires org.junit.jupiter.api;
    requires org.junit.jupiter.params;
    requires org.junit.platform.commons;

    requires java.logging;
    requires java.management;
    requires net.sf.saxon;
    requires org.slf4j;

    requires apache.mime4j.core; // Generated module name

    opens eu.cdevreeze.yaidom4j.test.core to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.conformance.xmltest to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.domtest to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.misc to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.misc.xbrltaxonomyexamples to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.parsetest to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.printtest to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.testsupport.saxon to org.junit.platform.commons;
    opens eu.cdevreeze.yaidom4j.test.testsupport.w3cdom to org.junit.platform.commons;
}
