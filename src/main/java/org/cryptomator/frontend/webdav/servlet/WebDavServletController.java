package org.cryptomator.frontend.webdav.servlet;

import org.cryptomator.frontend.webdav.ContextPathRegistry;
import org.cryptomator.frontend.webdav.ServerLifecycleException;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.eclipse.jetty.util.Callback;
import org.eclipse.jetty.util.FutureCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URISyntaxException;

public class WebDavServletController {

	private static final Logger LOG = LoggerFactory.getLogger(WebDavServletController.class);

	private final ServletContextHandler contextHandler;
	private final ContextHandlerCollection contextHandlerCollection;
	private final ServerConnector connector;
	private final ContextPathRegistry contextPathRegistry;
	private final String contextPath;

	WebDavServletController(ServletContextHandler contextHandler, ContextHandlerCollection contextHandlerCollection, ServerConnector connector, ContextPathRegistry contextPathRegistry, String contextPath) {
		this.contextHandler = contextHandler;
		this.contextHandlerCollection = contextHandlerCollection;
		this.connector = connector;
		this.contextPathRegistry = contextPathRegistry;
		this.contextPath = contextPath;
	}

	/**
	 * Convenience function to start this servlet.
	 * 
	 * @throws ServerLifecycleException If another servlet already uses the context path, or if the servlet could not be started for any unexpected reason.
	 */
	public void start() throws ServerLifecycleException {
		// outside the try block, so that the failure cleanup doesn't remove the other servlet's registration
		if (!contextPathRegistry.add(contextPath)) {
			throw new ServerLifecycleException("Context path already in use: " + contextPath);
		}
		try {
			// deployHandler is serialized with other deploys/undeploys on the same server, unlike addHandler
			var deployed = new FutureCallback();
			contextHandlerCollection.deployHandler(contextHandler, deployed);
			deployed.get();
			contextHandler.start();
			LOG.info("WebDavServlet started: " + contextPath);
		} catch (InterruptedException e) {
			undeployWithoutWaiting();
			Thread.currentThread().interrupt();
			throw new ServerLifecycleException("Servlet start was interrupted", e);
		} catch (Exception e) {
			undeployWithoutWaiting();
			throw new ServerLifecycleException("Servlet couldn't be started", e);
		}
	}

	// Cleanup after an interrupt or a failed start. Deploys and undeploys run one at a time in submission order, so this undeploy runs after a deployment that may
	// still be pending, without having to wait for either. If the aborted call already submitted an undeploy, this second one does nothing.
	private void undeployWithoutWaiting() {
		contextHandlerCollection.undeployHandler(contextHandler, Callback.from(() -> {}, e -> LOG.warn("Failed to undeploy servlet {}", contextPath, e)));
		contextPathRegistry.remove(contextPath);
	}

	/**
	 * Convenience function to stop this servlet.
	 * 
	 * @throws ServerLifecycleException If the servlet could not be stopped for any unexpected reason.
	 */
	public void stop() throws ServerLifecycleException {
		try {
			contextHandler.stop();
			var undeployed = new FutureCallback();
			contextHandlerCollection.undeployHandler(contextHandler, undeployed);
			undeployed.get();
			contextPathRegistry.remove(contextPath);
			LOG.info("WebDavServlet stopped: " + contextPath);
		} catch (InterruptedException e) {
			undeployWithoutWaiting();
			Thread.currentThread().interrupt();
			throw new ServerLifecycleException("Servlet stop was interrupted", e);
		} catch (Exception e) {
			throw new ServerLifecycleException("Servlet couldn't be stopped", e);
		}
	}

	/**
	 * @return A new http URI constructed from the servers bind addr and port as well as this servlet's contextPath.
	 */
	public URI getServletRootUri() {
		return getServletRootUri(connector.getHost());
	}

	private URI getServletRootUri(String hostname) {
		try {
			return new URI("http", null, hostname, connector.getLocalPort(), contextPath, null, null);
		} catch (URISyntaxException e) {
			throw new IllegalArgumentException("Unable to construct valid URI for given contextPath.", e);
		}
	}

}
