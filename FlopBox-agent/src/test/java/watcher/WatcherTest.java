package watcher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import client.Client;
import model.FileMetadata;

class WatcherTest {

    @Mock
    Client mockClient;

    Watcher watcher;
    String alias = "testAlias";

    @BeforeEach
    void setup() throws IOException {
        MockitoAnnotations.openMocks(this);
        watcher = new Watcher(mockClient, alias, 1);
    }

    @AfterEach
    void cleanup() {
        File dir = new File("data/" + alias);
        if (dir.exists()) {
            deleteFolderRecursively(dir.toPath());
        }
    }

    private void deleteFolderRecursively(Path path) {
        try (Stream<Path> walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder())
                .map(Path::toFile)
                .forEach(File::delete);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Test
    void testCreateDirAlias() {
        File dir = new File("data/" + alias);
        if (dir.exists()) dir.delete();

        watcher.createDirAlias();
        assertTrue(dir.exists());
        assertTrue(dir.isDirectory());
    }

    @Test
    void testRegisterSingleDirectory() throws IOException {
        Path path = Paths.get("data", alias);
        watcher.registerSingleDirectory(path);
        assertFalse(watcher.getKeyDirMap().isEmpty());
        assertTrue(watcher.getKeyDirMap().containsValue(path));
    }

    @Test
    void testCreateResourceForDirectory() throws Exception {
        Path dirPath = Paths.get("data", alias, "newDir");
        Files.createDirectories(dirPath);
        watcher.createResource(dirPath, watcher.getRootPath().relativize(dirPath));
        verify(mockClient, times(1)).mkdir(eq(alias), anyString());
        assertTrue(watcher.getKeyDirMap().containsValue(dirPath));
    }

    @Test
    void testCreateResourceForFile() throws Exception {
        Path filePath = Paths.get("data", alias, "file.txt");
        Files.createDirectories(filePath.getParent());
        Files.writeString(filePath, "test content");
        watcher.createResource(filePath, watcher.getRootPath().relativize(filePath));
        verify(mockClient, times(1)).uploadFile(eq(alias), any(), anyString());
    }

    @Test
    void testDeleteResource() throws Exception {
        Path filePath = Paths.get("somefile.txt");

        watcher.deleteResource(filePath);

        verify(mockClient, times(1)).deleteResource(alias, filePath.toString());
    }

    @Test
    void testGetStreamSupplierFromPathWherefileExists() throws Exception {
        Path filePath = Paths.get("data", alias, "test.txt");
        Files.createDirectories(filePath.getParent());
        Files.writeString(filePath, "data");
        Supplier<? extends InputStream> supplier = watcher.getStreamSupplierFromPath(filePath);
        assertNotNull(supplier.get());
    }

    @Test
    void testRemoveLocalFileNotPresentInTheFTPServer() throws IOException {
        Path filePath = Paths.get("data", alias, "tosupp.txt");
        Files.createDirectories(filePath.getParent());
        Files.writeString(filePath, "supp");
        Map<String, FileMetadata> remoteFiles = new HashMap<>();
        Map<String, Path> localFiles = new HashMap<>();
        localFiles.put("tosupp.txt", filePath);
        watcher.removeLocalFileNotPresentInTheFTPServer(remoteFiles, localFiles);
        assertFalse(Files.exists(filePath));
    }

    @Test
    void testDownloadNewFilesFromRemoteFiles() throws Exception {
        FileMetadata remoteFile = mock(FileMetadata.class);
        when(remoteFile.getPath()).thenReturn("file1.txt");
        when(remoteFile.getLastModified()).thenReturn("2025-01-01T00:00:00Z");
        watcher.setRemoteFilesData(new HashMap<>()); 
        List<FileMetadata> remoteFiles = List.of(remoteFile);
        watcher.downloadNewFilesFromRemoteFiles(remoteFiles);

        verify(mockClient, times(1)).download(eq(alias), eq("/file1.txt"), any(Path.class));
    }


}
