/*******************************************************************************
 * Copyright (c) 2016 Sebastian Stenzel and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the accompanying LICENSE.txt.
 *
 * Contributors:
 *     Sebastian Stenzel - initial API and implementation
 *******************************************************************************/
package org.cryptomator.frontend.webdav.servlet;

import org.cryptomator.frontend.webdav.ContextPathRegistry;
import org.cryptomator.webdav.core.filters.*;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Servlet;
import java.nio.file.Path;
import java.util.EnumSet;

public class WebDavServletFactory {

	private WebDavServletFactory(){}

	private static final String WILDCARD = "/*";

	public static ServletContextHandler createServletContext(Path rootPath, String contextPath) {
		final Servlet servlet = new FixedPathNioWebDavServlet(rootPath);
		final ServletContextHandler servletContext = new ServletContextHandler(contextPath, ServletContextHandler.SESSIONS);
		// serve the context path without trailing slash directly: mount URIs have none, and macOS fails to mount when it gets Jetty 12's 301 redirect (Jetty 10 sent 302)
		servletContext.setAllowNullPathInContext(true);
		final ServletHolder servletHolder = new ServletHolder(contextPath, servlet);
		servletContext.addServlet(servletHolder, WILDCARD);
		servletContext.addFilter(LoggingFilter.class, WILDCARD, EnumSet.of(DispatcherType.REQUEST));
		servletContext.addFilter(UnicodeResourcePathNormalizationFilter.class, WILDCARD, EnumSet.of(DispatcherType.REQUEST));
		servletContext.addFilter(PostRequestBlockingFilter.class, WILDCARD, EnumSet.of(DispatcherType.REQUEST));
		servletContext.addFilter(MkcolComplianceFilter.class, WILDCARD, EnumSet.of(DispatcherType.REQUEST));
		servletContext.addFilter(AcceptRangeFilter.class, WILDCARD, EnumSet.of(DispatcherType.REQUEST));
		servletContext.addFilter(MacChunkedPutCompatibilityFilter.class, WILDCARD, EnumSet.of(DispatcherType.REQUEST));
		return servletContext;
	}

	public static WebDavServletController createServletController(Path rootPath, String untrimmedContextPath, ServerConnector serverConnector, ContextHandlerCollection contextHandlerCollection, ContextPathRegistry contextPathRegistry) {
		var trimmedCtxPath = untrimmedContextPath;
		while (trimmedCtxPath.endsWith("/")) {
			trimmedCtxPath = trimmedCtxPath.substring(0, trimmedCtxPath.length() - 1);
		}
		String contextPath = trimmedCtxPath.startsWith("/") ? trimmedCtxPath : "/" + trimmedCtxPath;
		ServletContextHandler contextHandler = createServletContext(rootPath, contextPath);
		return new WebDavServletController(contextHandler, contextHandlerCollection, serverConnector, contextPathRegistry, contextPath);
	}

}
