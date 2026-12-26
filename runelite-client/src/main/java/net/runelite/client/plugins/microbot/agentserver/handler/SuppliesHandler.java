package net.runelite.client.plugins.microbot.agentserver.handler;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.client.plugins.microbot.supplies.SuppliesRun;

/** Trips to the bank and the Grand Exchange. They run in the background; {@code GET /supplies} tells how it goes. */
public class SuppliesHandler extends AgentHandler {
	private static final String BASE_PATH = "/supplies";

	public SuppliesHandler(Gson gson) {
		super(gson);
	}

	@Override
	public String getPath() {
		return BASE_PATH;
	}

	@Override
	protected void handleRequest(HttpExchange exchange) throws IOException {
		String sub = getSubPath(exchange, BASE_PATH);
		try {
			if (sub.isEmpty() || sub.equals("/")) {
				requireGet(exchange);
				sendJson(exchange, 200, status());
				return;
			}
			requirePost(exchange);
		} catch (HttpMethodException e) {
			sendJson(exchange, 405, errorResponse(e.getMessage()));
			return;
		}
		Map<String, Object> body = readJsonBody(exchange);
		Integer limit = getIntField(body, "limit");
		boolean started;
		switch (sub) {
			case "/get": {
				Map<String, Integer> items = new LinkedHashMap<>();
				if (body.get("items") instanceof Map) {
					((Map<?, ?>) body.get("items")).forEach((k, v) -> {
						if (v instanceof Number && ((Number) v).intValue() > 0) {
							items.put(String.valueOf(k), ((Number) v).intValue());
						}
					});
				}
				if (items.isEmpty()) {
					sendJson(exchange, 400, errorResponse("items is required, e.g. {\"Lobster\": 8}"));
					return;
				}
				started = SuppliesRun.get(items, !Boolean.FALSE.equals(getBooleanField(body, "carry")), limit);
				break;
			}
			case "/quest": {
				String name = getStringField(body, "name");
				if (name == null || name.isEmpty()) {
					sendJson(exchange, 400, errorResponse("name is required"));
					return;
				}
				started = SuppliesRun.quest(name, Boolean.TRUE.equals(getBooleanField(body, "started")), limit);
				break;
			}
			case "/kitten":
				started = SuppliesRun.kitten(Boolean.TRUE.equals(getBooleanField(body, "buy")));
				break;
			case "/bank-cat":
				started = SuppliesRun.bankCat();
				break;
			case "/stop":
				SuppliesRun.stop();
				sendJson(exchange, 200, status());
				return;
			default:
				sendJson(exchange, 404, errorResponse("Unknown endpoint: " + BASE_PATH + sub));
				return;
		}
		if (started) {
			sendJson(exchange, 200, status());
		} else {
			sendJson(exchange, 409, errorResponse("Another trip for supplies is still under way"));
		}
	}

	private static Map<String, Object> status() {
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("state", SuppliesRun.state().name());
		out.put("said", SuppliesRun.said());
		return out;
	}
}
