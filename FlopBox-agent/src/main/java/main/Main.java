package main;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Objects;

import client.Client;

public class Main {

    public static void main(String[] args) throws IOException, URISyntaxException, InterruptedException {
        HashMap<String,String[]> alias = new HashMap<>();
        try(BufferedReader buffer = new BufferedReader(new FileReader(args[3]))) {
            String line;
            while ((line = buffer.readLine()) != null) {
                String[] values = line.split(",");
                if (values.length == 3 && (!Objects.equals(values[0], "alias") && !Objects.equals(values[1], "username")) ) {
                	String[] val = {values[1], values[2]};
                    alias.put(values[0], val);
                }
            }
        }
        Client client = new Client(args[0],args[1],args[2]);
        client.setFTPList(alias);
        client.copyFTP();
    }
}
