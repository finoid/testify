package io.github.finoid.testify.testcontainers.extensions;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import io.github.finoid.testify.core.internal.Precondition;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Map;

/**
 * A JUnit extension that manages an MSSQLServer test container instance for integration and e2e tests.
 *
 * <pre>{@code
 * @RegisterExtension
 * static final MSSQLServerContainerExtension MSSQL = MSSQLServerContainerExtension.create(
 *     MSSQLServerContainerExtension.Configuration.defaultConfiguration()
 *         .dockerImage(DockerImageName.parse("<docker repository proxy>/mssql/server:2022-latest")
 *             .asCompatibleSubstituteFor("mcr.microsoft.com/mssql/server"))
 *         .reuse(true)
 *     );
 * };
 * }</pre>
 */
public class MSSQLServerContainerExtension implements BeforeAllCallback, AfterAllCallback {
    private final Configuration configuration;
    @Nullable
    private volatile MSSQLServerContainer container;

    private MSSQLServerContainerExtension() {
        this(Configuration.defaultConfiguration());
    }

    private MSSQLServerContainerExtension(final Configuration configuration) {
        this.configuration = Precondition.nonNull(configuration, "Configuration must not be null");

        configuration.validateSelf();
    }

    /**
     * Sets up the MSSQLServer container before all tests are run.
     *
     * @param context The context in which the given test is executed.
     */
    @Override
    @SuppressWarnings("resource")
    public void beforeAll(final ExtensionContext context) {
        if (container != null && container.isRunning()) {
            return; // Already started
        }

        synchronized (this) {
            if (container == null) {
                final MSSQLServerContainer newContainer = new MSSQLServerContainer(configuration.dockerImage)
                    .acceptLicense()
                    .withPassword(configuration.password)
                    .withConnectTimeoutSeconds(configuration.connectTimeoutSeconds)
                    .withReuse(configuration.reuse);
                if (configuration.bindsFixedHostPort()) {
                    newContainer.withCreateContainerCmdModifier(cmd -> cmd.withHostConfig(
                        HostConfig.newHostConfig()
                            .withPortBindings(new PortBinding(Ports.Binding.bindPort(configuration.hostPort), new ExposedPort(configuration.containerPort)))
                    ));
                }
                this.container = newContainer;
            }
            //noinspection DataFlowIssue
            container.start();
        }
    }

    @Override
    public void afterAll(final ExtensionContext context) throws Exception {
        // Stop only if not reusing, otherwise keep the container for performance purpose
        final MSSQLServerContainer container = this.container;
        if (container != null && container.isRunning() && !configuration.reuse) {
            container.stop();
        }
    }

    /**
     * Retrieves the host address of the MSSQLServer container.
     *
     * @return The host address of the container.
     * @throws IllegalStateException in case the container hasn't been created yet.
     */
    @SuppressWarnings("resource")
    public String getHost() {
        final MSSQLServerContainer container = ensureInitialized();

        return container.getHost();
    }

    /**
     * Retrieves the port number exposed to the MSSQLServer service inside the container.
     *
     * @return The exposed port number.
     * @throws IllegalStateException in case the container hasn't been created yet.
     */
    @SuppressWarnings("resource")
    public int getPort() {
        final MSSQLServerContainer container = ensureInitialized();

        return container.getFirstMappedPort();
    }

    /**
     * Retrieves the JdbcUrl from the MSSQLServer service inside the container.
     *
     * @return The jdbc url.
     * @throws IllegalStateException in case the container hasn't been created yet.
     */
    @SuppressWarnings("resource")
    public String getJdbcUrl() {
        final MSSQLServerContainer container = ensureInitialized();

        return container.getJdbcUrl();
    }

    /**
     * Retrieves the username used by the container.
     *
     * @return the username used by the container (usually "sa").
     * @throws IllegalStateException in case the container hasn't been created yet.
     */
    @SuppressWarnings("resource")
    public String getUsername() {
        final MSSQLServerContainer container = ensureInitialized();

        return container.getUsername();
    }

    /**
     * Retrieves the password configured for the container.
     *
     * @return the password configured for the container.
     */
    @SuppressWarnings("resource")
    public String getPassword() {
        final MSSQLServerContainer container = ensureInitialized();

        return container.getPassword();
    }

    /**
     * Returns {@code true} if the container has been initialized, false otherwise.
     *
     * @return {@code true} if the container has been initialized, false otherwise.
     */
    public boolean isContainerInitialized() {
        return container != null;
    }

    /**
     * Returns {@code true} if the container is running, false otherwise.
     *
     * @return {@code true} if the container is running, false otherwise.
     */
    public boolean isContainerRunning() {
        return container != null && container.isRunning();
    }

    /**
     * Convenience for Spring-style property injection.
     */
    public Map<String, String> toSpringDatasourceProperties() {
        return Map.of(
            "spring.datasource.url", getJdbcUrl(),
            "spring.datasource.username", getUsername(),
            "spring.datasource.password", getPassword()
        );
    }

    private MSSQLServerContainer ensureInitialized() {
        final MSSQLServerContainer container = this.container;
        if (container == null) {
            throw new IllegalStateException("MSSQLServerContainer is not created yet. Did you register the extension and let it start?");
        }
        return container;
    }

    /**
     * Factory method to create a new instance of MSSQLServerContainerExtension with default configuration.
     *
     * @return A new instance of MSSQLServerContainerExtension.
     */
    public static MSSQLServerContainerExtension create() {
        return new MSSQLServerContainerExtension(Configuration.defaultConfiguration());
    }

    /**
     * Factory method to create a new instance of MSSQLServerContainerExtension with custom configuration.
     *
     * @return A new instance of MSSQLServerContainerExtension.
     * @throws IllegalArgumentException in case of an invalid configuration
     */
    public static MSSQLServerContainerExtension create(final Configuration configuration) {
        return new MSSQLServerContainerExtension(configuration);
    }

    /**
     * Configuration class for {@link MSSQLServerContainerExtension}. Allows setting custom configurations for the MSSQLServer Docker container.
     */
    @Getter
    @NoArgsConstructor(access = AccessLevel.PRIVATE)
    public static class Configuration {
        private static final int RANDOM_HOST_PORT = 0;
        private static final int DEFAULT_CONTAINER_PORT = 1433;
        private static final int DEFAULT_CONNECTION_TIMEOUT_SECONDS = 240;

        private int hostPort = RANDOM_HOST_PORT;
        private int containerPort = DEFAULT_CONTAINER_PORT;
        private int connectTimeoutSeconds = DEFAULT_CONNECTION_TIMEOUT_SECONDS;
        private String password = "Secret1234";
        private boolean reuse = true;

        private DockerImageName dockerImage = DockerImageName.parse("mcr.microsoft.com/mssql/server:2022-latest");

        /**
         * Sets a fixed port on the host to which the container's port will be bound. By default, a random free port is
         * used, which avoids port conflicts; use {@link MSSQLServerContainerExtension#getPort()} or the connection getters to resolve it.
         *
         * @param hostPort The host port to bind, or {@code 0} for a random free port.
         * @return This Configuration object for chaining.
         */
        public Configuration hostPort(final int hostPort) {
            this.hostPort = hostPort;

            return this;
        }

        /**
         * Sets the port to be exposed from the container.
         *
         * @param containerPort The container port to expose.
         * @return This Configuration object for chaining.
         */
        public Configuration containerPort(final int containerPort) {
            this.containerPort = containerPort;

            return this;
        }

        /**
         * Sets the connection timeout in the container.
         *
         * @param connectTimeoutSeconds The connection timeout in seconds.
         * @return This Configuration object for chaining.
         */
        public Configuration connectTimeoutSeconds(final int connectTimeoutSeconds) {
            this.connectTimeoutSeconds = connectTimeoutSeconds;

            return this;
        }

        /**
         * Sets the password in the container.
         *
         * @param password The database password.
         * @return This Configuration object for chaining.
         * @throws IllegalArgumentException if the password is null
         */
        public Configuration password(final String password) {
            this.password = Precondition.nonNull(password, "Password must not be null.");

            return this;
        }

        /**
         * Sets the Docker image to be used for the MSSQLServer container.
         *
         * @param dockerImage The Docker image.
         * @return This Configuration object for chaining.
         * @throws IllegalArgumentException if the docker image is null
         */
        public Configuration dockerImage(final DockerImageName dockerImage) {
            this.dockerImage = Precondition.nonNull(dockerImage, "Docker image must not be null.");

            return this;
        }

        /**
         * Sets whether the container should be reused between tests runs.
         *
         * @param reuse whether the container should be reused.
         * @return This Configuration object for chaining.
         */
        public Configuration reuse(final boolean reuse) {
            this.reuse = reuse;

            return this;
        }

        private boolean bindsFixedHostPort() {
            return hostPort != RANDOM_HOST_PORT;
        }

        private void validateSelf() {
            if (containerPort <= 0 || containerPort > 65535) {
                throw new IllegalArgumentException("containerPort must be in 1..65535");
            }
            if (hostPort < 0 || hostPort > 65535) {
                throw new IllegalArgumentException("hostPort must be in 0..65535 (0 for a random free port)");
            }
            if (connectTimeoutSeconds <= 0) {
                throw new IllegalArgumentException("connectTimeoutSeconds must be > 0");
            }
            if (password.isBlank()) {
                throw new IllegalArgumentException("password must not be blank");
            }
        }

        /**
         * Returns the default configuration for the MSSQLServer container.
         *
         * @return Default configuration.
         */
        public static Configuration defaultConfiguration() {
            return new Configuration();
        }
    }
}
