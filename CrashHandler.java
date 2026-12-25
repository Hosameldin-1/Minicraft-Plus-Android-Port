package minicraft.core;

import minicraft.compat.Platform;
import minicraft.core.CrashHandler.ErrorInfo.ErrorType;
import minicraft.util.Logging;
import org.jetbrains.annotations.Nullable;

import java.io.PrintWriter;
import java.io.StringWriter;

/** Android/headless replacement for the Swing based crash dialogs. */
public class CrashHandler {
	public static void crashHandle(Thread thread, Throwable throwable) {
		crashHandle(throwable);
	}

	public static void crashHandle(Throwable throwable) {
		crashHandle(throwable, new ErrorInfo(true));
	}

	private static String trace(Throwable t) {
		StringWriter s = new StringWriter();
		t.printStackTrace(new PrintWriter(s));
		return s.toString();
	}

	private static boolean crashing = false;

	/** Shows the crash to the user (the host blocks until it is dismissed) and then terminates. */
	public static void crashHandle(Throwable throwable, ErrorInfo info) {
		synchronized (CrashHandler.class) {
			if (crashing) return;
			crashing = true;
		}
		Logging.CRASHHANDLER.error(throwable);
		Logging.CRASHHANDLER.error("Crash: " + info.type.name + ": " + info.title + (info.message != null ? ": " + info.message : ""));
		Platform.host.showCrash("Crash: " + info.type.name + " - " + info.title,
			(info.message != null ? info.message + "\n\n" : "") + trace(throwable), true);
		System.exit(info.type.exitCode);
	}

	public static void errorHandle(Throwable throwable) {
		errorHandle(throwable, new ErrorInfo());
	}

	public static void errorHandle(Throwable throwable, ErrorInfo info) {
		errorHandle(throwable, info, null);
	}

	/** Non fatal: logged (and shown for serious errors without blocking the game), then the handler is run. */
	public static void errorHandle(Throwable throwable, ErrorInfo info, @Nullable Action handling) {
		Logging.CRASHHANDLER.error(info.type.name + ": " + info.title + (info.message != null ? ": " + info.message : ""));
		Logging.CRASHHANDLER.error(throwable);
		if (info.serious) Platform.host.showCrash("Error: " + info.title, (info.message != null ? info.message + "\n\n" : "") + trace(throwable), false);
		if (handling != null) handling.act();
	}

	public static class ErrorInfo {
		public final String title;
		public final ErrorType type;
		public final String message;
		public final boolean serious;

		public ErrorInfo() {
			this(false);
		}

		public ErrorInfo(boolean crashing) {
			this(crashing ? "General Application Crash" : "General Application Error",
				crashing ? ErrorType.DEFAULT : ErrorType.REPORT);
		}

		public ErrorInfo(String topic) {
			this(topic, ErrorType.DEFAULT);
		}

		public ErrorInfo(String topic, ErrorType type) {
			this(topic, type, type.exitCode != 0);
		}

		public ErrorInfo(String topic, ErrorType type, boolean serious) {
			this(topic, type, serious, null);
		}

		public ErrorInfo(String topic, ErrorType type, String message) {
			this(topic, type, type.exitCode < 0, message);
		}

		public ErrorInfo(String topic, ErrorType type, boolean serious, String message) {
			this.title = topic;
			this.type = type;
			this.message = message;
			this.serious = serious;
		}

		/**
		 * The error types. Add more types when needed.
		 */
		public static enum ErrorType {
			DEFAULT(-1, "Unhandled error"),
			UNEXPECTED(-2, "Unexpected error"),
			UNHANDLEABLE(-3, "Unhandleable error"),
			SERIOUS(1, "Serious error"),
			HANDLED(0, "Handled error"),
			REPORT(0, "Error report"),
			;

			/**
			 * The exit codes are referring to https://www.techiedelight.com/exit-codes-java-system-exit-method/
			 */
			public final int exitCode;
			public final String name;

			ErrorType(int exitCode, String message) {
				this.exitCode = exitCode;
				this.name = message;
			}
		}
	}
}
