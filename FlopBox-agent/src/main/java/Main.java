import java.io.*;
import java.util.HashMap;

import client.Client;
import javafx.util.Pair;

public class Main {

    public static void main(String[] args) throws IOException {
        HashMap<String,Pair<String,String>> alias = new HashMap<>();
        try(BufferedReader buffer = new BufferedReader(new FileReader(args[3]))) {
            String line;
            while ((line = buffer.readLine()) != null) {
                String[] values = line.split(",");
                if (values.length == 3) {
                    alias.put(values[0], new Pair<>(values[1], values[2]));
                }
            }
        }
        Client client = new Client(args[0],args[1],args[2]);
        client.setFTPList(alias);


    }
}
