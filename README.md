# sr2-AgentFlopBox-Engels-Hely

Application cliente pour la plate-forme FlopBox 

Engels Redwane <br>
Hely Angel 

20/05/2025

## Introduction 

Cett application permet de synchroniser des réperoires locals avec des répertoires de serveurs FTP et inversement.

## Instruction de build et d'exécution

Dans un premier terminal : 

- se mettre dans le dossier **FlopBox-server**
- lancez la commande `mvn package` 
- lancez la commande `mvn exec:java` 

Dans un second terminal : 

- se mettre dans le dossier **FlopBox-agent** 
- lancer la commande curl : `curl http://localhost:8080/users -X POST -H "Content-type: application/json" -d '{"username" : "<username>", "password" : "<password>"}'` pour créer un utilisateur flopBox 
- lancer la commande curl : `curl http://localhost:8080/bob/ftp -X POST -H "Content-type: application/json" -d '{"username" : "<username>", "alias" : "<alias>", "host" : "<addresse_ip>", "port" : "<port>"}'` pour ajouter un serveur FTP

Les commandes curls disponible sont dans le répertoire **FlopBox-server/docs**

Dans le même terminal ou dans un autre : 
- lancer la commande : `mvn clean package`
- lancer la commande : `java -jar .\target\Agent-jar-with-dependencies.jar http://localhost:8080 <username> <password> config.csv`

le fichier **config.csv** contient respectivement l'alias, le nom d'utilisateur et le mot de passe du serveur ftp.   



## Architecture

## Code Samples

## Diagramme de classes

![](./FlopBox-agent/docs/images/diagram_class.svg)


mvn clean package; java -jar .\target\Agent-jar-with-dependencies.jar http://localhost:8080 bob 1234 config.csv