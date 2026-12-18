package shrinklab

import com.sun.net.httpserver.{HttpExchange, HttpServer}
import java.net.{InetSocketAddress, URLDecoder}
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

object Server {
  def start(port: Int): HttpServer = {
    val server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0)
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor())

    server.createContext("/api/suites", (ex: HttpExchange) => {
      if (ex.getRequestMethod == "GET") {
        sendJson(ex, 200, Json.encodeSuiteList(Suites.all))
      } else {
        sendJson(ex, 405, Json.encodeError("Method not allowed"))
      }
    })

    server.createContext("/api/run", (ex: HttpExchange) => {
      if (ex.getRequestMethod == "GET") {
        val params = parseQuery(ex.getRequestURI.getRawQuery)
        val suiteId = params.getOrElse("suite", "sort-idempotence")
        val seedStr = params.getOrElse("seed", Suites.all.find(_.id == suiteId).map(_.defaultSeed).getOrElse("0x5f3759df00001a2b"))
        val maxTests = params.get("tests").flatMap(s => s.toIntOption).getOrElse(200)
        val seed = Rng.parseSeed(seedStr).getOrElse(0x5f3759df00001a2bL)

        Suites.runById(suiteId, seed, maxTests) match {
          case Some(res) => sendJson(ex, 200, Json.encodeResult(res))
          case None      => sendJson(ex, 404, Json.encodeError(s"Unknown suite: $suiteId"))
        }
      } else {
        sendJson(ex, 405, Json.encodeError("Method not allowed"))
      }
    })

    server.createContext("/", (ex: HttpExchange) => {
      val rawPath = ex.getRequestURI.getPath
      val target = if (rawPath == "/" || rawPath.isEmpty) "/index.html" else rawPath
      if (target.contains("..")) {
        sendText(ex, 400, "Bad request", "text/plain")
      } else {
        val resourcePath = s"web$target"
        val stream = Option(getClass.getClassLoader.getResourceAsStream(resourcePath))
        stream match {
          case Some(in) =>
            try {
              val bytes = in.readAllBytes()
              val headers = ex.getResponseHeaders
              headers.set("Content-Type", contentTypeFor(target))
              headers.set("Cache-Control", "no-store")
              ex.sendResponseHeaders(200, bytes.length)
              val out = ex.getResponseBody
              out.write(bytes)
              out.close()
            } finally {
              in.close()
            }
          case None =>
            sendJson(ex, 404, Json.encodeError("Not found"))
        }
      }
    })

    server.start()
    server
  }

  private def parseQuery(raw: String): Map[String, String] = {
    if (raw == null || raw.isEmpty) Map.empty
    else {
      raw.split("&").flatMap { pair =>
        val idx = pair.indexOf('=')
        if (idx > 0) {
          val k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8)
          val v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8)
          Some(k -> v)
        } else None
      }.toMap
    }
  }

  private def contentTypeFor(path: String): String =
    if (path.endsWith(".html")) "text/html; charset=utf-8"
    else if (path.endsWith(".css")) "text/css; charset=utf-8"
    else if (path.endsWith(".js")) "application/javascript; charset=utf-8"
    else if (path.endsWith(".svg")) "image/svg+xml"
    else if (path.endsWith(".png")) "image/png"
    else "application/octet-stream"

  private def sendJson(ex: HttpExchange, status: Int, body: String): Unit =
    sendText(ex, status, body, "application/json; charset=utf-8")

  private def sendText(ex: HttpExchange, status: Int, body: String, contentType: String): Unit = {
    val bytes = body.getBytes(StandardCharsets.UTF_8)
    val headers = ex.getResponseHeaders
    headers.set("Content-Type", contentType)
    headers.set("Access-Control-Allow-Origin", "*")
    ex.sendResponseHeaders(status, bytes.length)
    val out = ex.getResponseBody
    out.write(bytes)
    out.close()
  }
}
