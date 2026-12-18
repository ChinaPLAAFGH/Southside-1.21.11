package dev.southside.utils.http;

import dev.southside.Southside;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.southside.utils.DateJsonDeserializer;
import dev.southside.utils.JsonUtil;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.Charset;
import java.util.Date;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;
import org.apache.http.HttpEntity;
import org.apache.http.HttpHost;
import org.apache.http.HttpResponse;
import org.apache.http.client.CookieStore;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.BasicCookieStore;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;

public class HttpRequestFactory {
    private static final Gson GSON = new GsonBuilder()
            .setExclusionStrategies(new JsonUtil.AnnotationExclusionStrategy())
            .registerTypeAdapter(Date.class, new DateJsonDeserializer())
            .create();

    public static HttpRequestBuilder createPost(String url) {
        return createRequest(HttpMethod.POST, url);
    }

    public static HttpRequestBuilder createGet(String url) {
        return createRequest(HttpMethod.GET, url);
    }

    public static HttpRequestBuilder createRequest(HttpMethod method, String url) {
        return new HttpRequestBuilder(method, url);
    }

    public enum HttpMethod {
        GET,
        POST
    }

    @FunctionalInterface
    public interface HttpEntityMapper<T> {
        T mapEntity(HttpEntity entity);
    }

    @FunctionalInterface
    public interface HttpResponseMapper<T> {
        T mapResponse(HttpResponse response);
    }

    @FunctionalInterface
    public interface HttpResultCallback<T> {
        T getResult();
    }

    public static class HttpRequestBuilder {
        private final HttpClientContext context = HttpClientContext.create();
        private final CookieStore cookieStore = new BasicCookieStore();
        private final HttpRequestBase request;
        private final RequestConfig.Builder requestConfig = RequestConfig.custom();
        private boolean keepAlive = true;
        private String charset = "UTF-8";

        public HttpRequestBuilder(HttpMethod method, String url) {
            request = method.equals(HttpMethod.GET) ? new HttpGet(url) : new HttpPost(url);
            defaultCookieSpec();
            context.setCookieStore(cookieStore);
            setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/112.0.0.0 Safari/537.36");
        }

        public HttpRequestBuilder setProxy(String host, int port) {
            requestConfig.setProxy(new HttpHost(host, port));
            return this;
        }

        public HttpRequestBuilder defaultCookieSpec() {
            requestConfig.setCookieSpec("default");
            return this;
        }

        public HttpRequestBuilder closeConnection() {
            keepAlive = false;
            return this;
        }

        public HttpRequestBuilder setCharset(String charset) {
            this.charset = charset;
            return this;
        }

        public HttpRequestBuilder setHeader(String name, Object value) {
            request.setHeader(name, value.toString());
            return this;
        }

        public HttpRequestBuilder setAccept(String accept) {
            request.setHeader("Accept", accept);
            return this;
        }

        public HttpRequestBuilder acceptJson() {
            return setAccept("application/json, text/json, text/x-json, text/javascript");
        }

        public HttpRequestBuilder acceptAll() {
            return setAccept("*/*");
        }

        public HttpRequestBuilder setAuthorization(String authorization) {
            request.setHeader("Authorization", authorization);
            return this;
        }

        public HttpRequestBuilder setBearerToken(String token) {
            return setAuthorization("Bearer " + token);
        }

        public HttpRequestBuilder setUserAgent(String userAgent) {
            request.setHeader("User-Agent", userAgent);
            return this;
        }

        public HttpRequestBuilder setCookie(String cookie) {
            request.setHeader("Cookie", cookie);
            return this;
        }

        public HttpRequestBuilder setFormBody(String body) {
            request.setHeader("Content-Type", ContentType.APPLICATION_FORM_URLENCODED.getMimeType());
            if (request instanceof HttpPost post) {
                post.setEntity(new StringEntity(body, ContentType.APPLICATION_FORM_URLENCODED.withCharset(charset)));
            }
            return this;
        }

        public HttpRequestBuilder setFormEntity(StringEntity entity) {
            request.setHeader("Content-Type", ContentType.APPLICATION_FORM_URLENCODED.getMimeType());
            if (request instanceof HttpPost post) {
                post.setEntity(entity);
            }
            return this;
        }

        public HttpRequestBuilder setJsonBody(String json) {
            request.setHeader("Content-Type", ContentType.APPLICATION_JSON.getMimeType());
            if (request instanceof HttpPost post) {
                post.setEntity(new StringEntity(json, ContentType.APPLICATION_JSON.withCharset(charset)));
            }
            return this;
        }

        public HttpRequestBuilder setJsonFrom(Object value) {
            return setJsonBody(GSON.toJson(value));
        }

        public HttpRequestBuilder setBinaryBody(byte[] bytes) {
            request.setHeader("Content-Type", ContentType.DEFAULT_BINARY.getMimeType());
            if (request instanceof HttpPost post) {
                post.setEntity(new ByteArrayEntity(bytes));
            }
            return this;
        }

        public HttpRequestBuilder setBinaryBodyFromString(Function<String, byte[]> encoder, String value) {
            return setBinaryBody(encoder.apply(value));
        }

        public HttpRequestBuilder setBinaryBodyFromJson(Function<String, byte[]> encoder, Object value) {
            return setBinaryBody(encoder.apply(GSON.toJson(value)));
        }

        private void prepareRequest() {
            if (!keepAlive) {
                request.setHeader("Connection", "close");
            }
            request.setConfig(requestConfig.build());
        }

        public <T> T executeWithCallback(HttpResultCallback<T> callback) {
            try (CloseableHttpClient client = HttpClientBuilder.create().build()) {
                prepareRequest();
                client.execute(request);
                return callback.getResult();
            } catch (IOException exception) {
                Southside.LOGGER.error("Unexpected error in HttpRequestFactory", exception);
                return null;
            }
        }

        public <T> T executeWithResponseMapper(HttpResponseMapper<T> mapper) {
            try (CloseableHttpClient client = HttpClientBuilder.create().build()) {
                prepareRequest();
                CloseableHttpResponse response = client.execute(request);
                return mapper.mapResponse(response);
            } catch (IOException exception) {
                Southside.LOGGER.error("Unexpected error in HttpRequestFactory", exception);
                return null;
            }
        }

        public <T> T executeWithEntityMapper(HttpEntityMapper<T> mapper) {
            try (CloseableHttpClient client = HttpClientBuilder.create().build()) {
                prepareRequest();
                CloseableHttpResponse response = client.execute(request, context);
                return mapper.mapEntity(response.getEntity());
            } catch (IOException exception) {
                Southside.LOGGER.error("Unexpected error in HttpRequestFactory", exception);
                return null;
            }
        }

        public void executeAndDiscard() {
            executeWithEntityMapper(entity -> null);
        }

        public HttpEntity getEntity() {
            return executeWithEntityMapper(entity -> entity);
        }

        public InputStream getInputStream() {
            return executeWithEntityMapper(HttpRequestBuilder::getEntityStream);
        }

        public byte[] getBytes() {
            return readBytesWithBufferSize(4096);
        }

        public byte[] readBytesWithBufferSize(int bufferSize) {
            return executeWithEntityMapper(entity -> readEntityBytes(bufferSize, entity));
        }

        public static byte[] readEntityBytes(int bufferSize, HttpEntity entity) {
            try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[bufferSize];
                int bytesRead;
                while ((bytesRead = entity.getContent().read(buffer)) > 0) {
                    output.write(buffer, 0, bytesRead);
                }
                return output.toByteArray();
            } catch (IOException exception) {
                return null;
            }
        }

        private static InputStream getEntityStream(HttpEntity entity) {
            try {
                return entity.getContent();
            } catch (IOException exception) {
                return null;
            }
        }

        public String getBody() {
            return new String(getBytes(), Charset.forName(charset));
        }

        public Stream<String> getLines() {
            return Stream.of(getBody().split("\\r?\\n"));
        }

        public <T> T getJson(Type type) {
            String body = getBody();
            return body == null ? null : GSON.fromJson(body, type);
        }

        public <T> T mapBytes(Function<byte[], T> mapper) {
            return mapper.apply(getBytes());
        }

        public <A, T> T mapBytesWithArg(BiFunction<byte[], A, T> mapper, A argument) {
            return mapper.apply(getBytes(), argument);
        }

        public <T> T mapBody(Function<String, T> mapper) {
            return mapper.apply(getBody());
        }

        public <A, T> T mapBodyWithArg(BiFunction<String, A, T> mapper, A argument) {
            return mapper.apply(getBody(), argument);
        }

        public <T> T parseJson(Function<byte[], String> decoder, Type type) {
            String json = decoder.apply(getBytes());
            return json == null ? null : GSON.fromJson(json, type);
        }

        public <T> T mapBytesThenParseJson(BiFunction<byte[], String, String> decoder, String argument, Type type) {
            String json = decoder.apply(getBytes(), argument);
            return json == null ? null : GSON.fromJson(json, type);
        }

        public <T> T mapBodyThenParseJson(BiFunction<String, String, String> mapper, String argument, Type type) {
            String json = mapper.apply(getBody(), argument);
            return json == null ? null : GSON.fromJson(json, type);
        }

        public <T> T mapBodyThenParseJsonWithType(Function<String, String> mapper, Type type) {
            String json = mapper.apply(getBody());
            return json == null ? null : GSON.fromJson(json, type);
        }
    }
}
