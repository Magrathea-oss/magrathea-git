package works.magrathea.git.acceptance;

import static io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

@Suite
@IncludeEngines("cucumber")
@SelectPackages("features")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "works.magrathea.git.acceptance")
@ConfigurationParameter(
        key = FILTER_TAGS_PROPERTY_NAME,
        value = "@REQ-GOV-034.1 or @REQ-GOV-034.2 or @REQ-GOV-034.3 or @REQ-GOV-034.4"
                + " or @REQ-GOV-034.5 or @REQ-GOV-034.6 or @REQ-GOV-034.7 or @REQ-GOV-034.8")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty,summary")
@ConfigurationParameter(
        key = "cucumber.object-factory",
        value = "io.cucumber.core.backend.DefaultObjectFactory")
class ReqGov034AcceptanceIT {
}
