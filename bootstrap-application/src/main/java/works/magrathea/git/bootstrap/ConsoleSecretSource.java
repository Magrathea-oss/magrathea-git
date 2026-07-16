package works.magrathea.git.bootstrap;

/** TTY abstraction that supplies a mutable secret without command arguments or environment. */
@FunctionalInterface
public interface ConsoleSecretSource {

    char[] readSecret();
}
