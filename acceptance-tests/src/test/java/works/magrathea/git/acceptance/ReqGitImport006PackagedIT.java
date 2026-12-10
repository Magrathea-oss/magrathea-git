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
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "works.magrathea.git.acceptance.reqweb003")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "@REQ-GIT-IMPORT-006 or @REQ-GIT-IMPORT-008 or @REQ-GIT-IMPORT-009 or @REQ-GIT-IMPORT-014")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty,summary")
@ConfigurationParameter(key = "cucumber.object-factory", value = "io.cucumber.core.backend.DefaultObjectFactory")
class ReqGitImport006PackagedIT {}
