package main;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import client.Client;

public class Main {
	
	public static Map<String,String[]> getAliasMap(String configcsv) throws IOException {
		HashMap<String,String[]> aliasMap = new HashMap<>();
        try(BufferedReader buffer = new BufferedReader(new FileReader(configcsv))) {
            String line;
            while ((line = buffer.readLine()) != null) {
                String[] values = line.split(",");
                if (values.length == 3 && (!Objects.equals(values[0], "alias") && !Objects.equals(values[1], "username")) ) {
                	String[] val = {values[1], values[2]};
                    aliasMap.put(values[0], val);
                }
            }
        }
        return aliasMap;
	}

    public static void main(String[] args) throws IOException, URISyntaxException, InterruptedException {
    	String url = args[0];
    	String username = args[1];
    	String password = args[2];
    	String configcsv = args[3];
        Map<String,String[]> aliasMap = getAliasMap(configcsv);
        Client client = new Client(url, username, password);
        client.setFTPList(aliasMap);
        client.run();
    }
}
