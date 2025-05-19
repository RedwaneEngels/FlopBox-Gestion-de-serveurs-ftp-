package client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import model.FileMetadata;

class ClientTest {

    private static final String BASE_URL = "http://localhost:8080";
    private static final String FB_USER   = "bob";
    private static final String FB_PWD    = "sesame";

    private Client client;              
    private HttpClient mockHttpClient;

    @BeforeEach
    void init() throws Exception {
        mockHttpClient = mock(HttpClient.class);
        client = new Client(BASE_URL, FB_USER, FB_PWD);
        Field f = Client.class.getDeclaredField("client");
        f.setAccessible(true);
        f.set(client, mockHttpClient);

        Map<String, String[]> ftpList = new HashMap<>();
        ftpList.put("myFtp", new String[]{"ftpUser", "ftpPwd"});
        client.setFTPList(ftpList);
    }

    @SuppressWarnings("unchecked")
	@Test
    void testReturnsDeserialisedList() throws Exception {
        String json = "[ {\"path\":\"a.txt\",\"size\":10,\"lastModified\":\"2025-01-01T00:00:00Z\"} ]";
		HttpResponse<String> res = mock(HttpResponse.class);
        when(res.body()).thenReturn(json);
        when(res.statusCode()).thenReturn(200);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(res);

        List<FileMetadata> files = client.getRemoteListingMetaData("myFtp");
        assertEquals(1, files.size());
        assertEquals("a.txt", files.get(0).getPath());
    }
    
    @TempDir Path temp;
    
    @SuppressWarnings("unchecked")
	@Test
    void testDownload() throws IOException, URISyntaxException, InterruptedException {
        Path target = temp.resolve("a.txt");
        InputStream body = new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8));
        HttpResponse<InputStream> resp = mock(HttpResponse.class);
        when(resp.body()).thenReturn(body);
        when(resp.statusCode()).thenReturn(200);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(resp);

        client.download("myFtp", "/a.txt", target);

        assertTrue(Files.exists(target));
        assertEquals("hello", Files.readString(target));
    }
    
    @SuppressWarnings("unchecked")
    @Test
    void TestMkdir() throws Exception {
        HttpResponse<InputStream> res = (HttpResponse<InputStream>) mock(HttpResponse.class);
        when(res.statusCode()).thenReturn(200);
        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(res);

        client.mkdir("myFtp", "dir/sub");

        ArgumentCaptor<HttpRequest> cap = ArgumentCaptor.forClass(HttpRequest.class);
        verify(mockHttpClient).send(cap.capture(), any());
        HttpRequest sent = cap.getValue();
        assertEquals("POST", sent.method());
        assertTrue(sent.uri().toString().endsWith("/ftp/myFtp/mkdir/dir/sub"));
        assertEquals("ftpUser", sent.headers().firstValue("usernameFTP").orElseThrow());
    }


	@SuppressWarnings("unchecked")
	@Test
	void testDeleteResource() throws Exception {
	    HttpResponse<InputStream> ok = (HttpResponse<InputStream>) mock(HttpResponse.class);
	    when(ok.statusCode()).thenReturn(200);
	    when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
	            .thenReturn(ok);
	
	    client.deleteResource("myFtp", "/foo/file.txt");
	
	    ArgumentCaptor<HttpRequest> cap = ArgumentCaptor.forClass(HttpRequest.class);
	    verify(mockHttpClient, times(2)).send(cap.capture(), any());
	    HttpRequest patchReq = cap.getAllValues().get(1);
	    assertEquals("PATCH", patchReq.method());
	    assertTrue(patchReq.headers().firstValue("newPath").orElse("").startsWith("deleted/"));
	}
	
	@SuppressWarnings("deprecation")
    @Test
    void buildsRequestWithMultipartAndHeaders() throws Exception {
		CloseableHttpClient  mockClient = mock(CloseableHttpClient.class);
		CloseableHttpResponse  mockResp   = mock(CloseableHttpResponse.class);
        when(mockResp.getCode()).thenReturn(200);
        when(mockClient.execute(any(HttpPost.class)))
                .thenReturn(mockResp);

        try (MockedStatic<HttpClientBuilder> mockedStatic = mockStatic(HttpClientBuilder.class)) {
        	HttpClientBuilder mockBuilder = mock(HttpClientBuilder.class);
            when(mockBuilder.build()).thenReturn(mockClient);
            mockedStatic.when(HttpClientBuilder::create)
                        .thenReturn(mockBuilder);

            client.uploadFile("myFtp", () -> new ByteArrayInputStream("data".getBytes()), "/dir/file.txt");

            var postCaptor = ArgumentCaptor.forClass(HttpPost.class);
            verify(mockClient).execute(postCaptor.capture());
            var post = postCaptor.getValue();
            assertTrue(post.getUri().toString().endsWith("/ftp/myFtp/upl"));
            assertEquals(FB_PWD, post.getFirstHeader("passwordFB").getValue());
            assertNotNull(post.getEntity());
        }
    }
}
