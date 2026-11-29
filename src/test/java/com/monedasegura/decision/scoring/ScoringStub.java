package com.monedasegura.decision.scoring;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A scoring-service on an ephemeral port for the model endpoints: it answers each {@code "METHOD /path"} as told
 * (404 otherwise) and records every request it received.
 */
public final class ScoringStub {

	private final Map<String, Answer> answers = new ConcurrentHashMap<>();

	private final List<Request> requests = new CopyOnWriteArrayList<>();

	private HttpServer server;

	private ExecutorService executor;

	public ScoringStub start() {
		try {
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		executor = Executors.newCachedThreadPool();
		server.setExecutor(executor);
		server.createContext("/", this::handle);
		server.start();
		return this;
	}

	public void stop() {
		server.stop(0);
		executor.shutdownNow();
	}

	public String baseUrl() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	/** Blocks until the stub answers HTTP, then forgets the probe request. */
	public void awaitReady() {
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		HttpRequest probe = HttpRequest.newBuilder(URI.create(baseUrl() + "/__ready"))
			.timeout(Duration.ofSeconds(5))
			.build();
		try {
			client.send(probe, HttpResponse.BodyHandlers.discarding());
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
		requests.removeIf(request -> request.path().equals("/__ready"));
	}

	public void answer(String method, String path, int status, String body) {
		answer(method, path, status, body, 0);
	}

	public void answer(String method, String path, int status, String body, long delayMillis) {
		answers.put(method + " " + path, new Answer(status, body, delayMillis));
	}

	public void reset() {
		answers.clear();
		requests.clear();
	}

	public List<Request> requests() {
		return List.copyOf(requests);
	}

	public List<Request> requests(String method, String path) {
		return requests.stream().filter(r -> r.method().equals(method) && r.path().equals(path)).toList();
	}

	private void handle(HttpExchange exchange) throws IOException {
		try (exchange) {
			String method = exchange.getRequestMethod();
			String path = exchange.getRequestURI().getPath();
			String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			requests.add(new Request(method, path, exchange.getRequestHeaders(), body));
			Answer answer = answers.getOrDefault(method + " " + path,
					new Answer(404, "{\"title\":\"Not Found\",\"status\":404}", 0));
			if (answer.delayMillis() > 0) {
				Thread.sleep(answer.delayMillis());
			}
			byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders()
				.set("Content-Type", answer.status() < 400 ? "application/json" : "application/problem+json");
			exchange.sendResponseHeaders(answer.status(), bytes.length);
			exchange.getResponseBody().write(bytes);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	public record Request(String method, String path, Headers headers, String body) {

	}

	private record Answer(int status, String body, long delayMillis) {

	}

}
