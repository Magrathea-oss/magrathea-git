package works.magrathea.git.acceptance;

import static io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

/**
 * REQ-SSH-SVC-009 runner: hosted repository storage created by the online path
 * keeps the owner-only installation layout that the SSH runtime validator
 * requires, over real filesystem storage.
 */
@Suite
@IncludeEngines("cucumber")
@SelectPackages("features")
@ConfigurationParameter(
        key = GLUE_PROPERTY_NAME,
        value = "works.magrathea.git.reqsshsvc009.acceptance")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "@REQ-SSH-SVC-009")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty,summary")
@ConfigurationParameter(
        key = "cucumber.object-factory",
        value = "io.cucumber.core.backend.DefaultObjectFactory")
class ReqSshSvc009AcceptanceTest {
}
