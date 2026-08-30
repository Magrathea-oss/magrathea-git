package works.magrathea.git.reqsqlite013.acceptance;

import static io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

/** Dedicated Cucumber runner for the bounded REQ-SQLITE-013 development slice. */
@Suite
@IncludeEngines("cucumber")
@SelectPackages("features")
@ConfigurationParameter(
        key = GLUE_PROPERTY_NAME,
        value = "works.magrathea.git.reqsqlite013.acceptance")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "@REQ-SQLITE-013")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty,summary")
@ConfigurationParameter(
        key = "cucumber.object-factory",
        value = "io.cucumber.core.backend.DefaultObjectFactory")
class ReqSqlite013AcceptanceTest {
}
