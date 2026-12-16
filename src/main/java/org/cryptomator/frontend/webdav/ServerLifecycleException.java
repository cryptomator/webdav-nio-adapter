package org.cryptomator.frontend.webdav;

public class ServerLifecycleException extends RuntimeException {

	public ServerLifecycleException(String message) {
		super(message);
	}

	public ServerLifecycleException(String message, Throwable cause) {
		super(message, cause);
	}

}
