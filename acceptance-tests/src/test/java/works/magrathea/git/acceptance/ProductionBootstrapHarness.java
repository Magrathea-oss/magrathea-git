package works.magrathea.git.acceptance;

import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;

/** Loads the production bootstrap classes from their reactor output, including after Boot repackaging. */
final class ProductionBootstrapHarness {

    record Launch(boolean localAdminCommand, int exitCode) {
    }

    @FunctionalInterface
    interface SecretSource {
        char[] readSecret();
    }

    Launch launch(
            String[] arguments,
            InputStream standardInput,
            SecretSource secretSource,
            PrintStream standardOutput,
            PrintStream standardError,
            Runnable webStartup) {
        try (URLClassLoader bootstrapLoader = new URLClassLoader(
                new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader())) {
            Class<?> consoleSecretSource = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.ConsoleSecretSource");
            Object consoleProxy = Proxy.newProxyInstance(
                    bootstrapLoader,
                    new Class<?>[] {consoleSecretSource},
                    (proxy, method, methodArguments) -> {
                        if ("readSecret".equals(method.getName())) {
                            return secretSource.readSecret();
                        }
                        if ("toString".equals(method.getName())) {
                            return "console-secret-source";
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
            Class<?> application = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            Object result = application.getMethod(
                            "launch",
                            String[].class,
                            InputStream.class,
                            consoleSecretSource,
                            PrintStream.class,
                            PrintStream.class,
                            Runnable.class)
                    .invoke(
                            null,
                            arguments,
                            standardInput,
                            consoleProxy,
                            standardOutput,
                            standardError,
                            webStartup);
            boolean localAdminCommand = (boolean) result.getClass()
                    .getMethod("localAdminCommand")
                    .invoke(result);
            int exitCode = (int) result.getClass().getMethod("exitCode").invoke(result);
            return new Launch(localAdminCommand, exitCode);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException runtimeFailure) {
                throw runtimeFailure;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Production bootstrap invocation failed", cause);
        } catch (ReflectiveOperationException | java.io.IOException failure) {
            throw new IllegalStateException("Production bootstrap classes are unavailable", failure);
        }
    }

    private static URL bootstrapClassesUrl() throws MalformedURLException {
        Path root = Path.of("").toAbsolutePath().normalize();
        if (!java.nio.file.Files.isDirectory(root.resolve("bootstrap-application"))) {
            root = root.getParent();
        }
        return root.resolve("bootstrap-application/target/classes").toUri().toURL();
    }
}
