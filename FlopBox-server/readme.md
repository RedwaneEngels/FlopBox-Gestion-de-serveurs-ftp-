# SR2-FlopBox-Hely

Plate-forme proxy FlopBox

Angel Hely 

17/04/2025

## Introduction

La plate-forme proxy FlopBox permet de centraliser la gestion de fichiers distants stockés dans des serveurs FTP tiers.

## Instruction de build et d'exécution 

Pour build le projet, suivez les instructions suivantes :

- se mettre à la racine du projet
- lancez la commande `mvn package` 
- lancez la commande `mvn javadoc:javadoc` pour créer la javadoc du projet puis rendez-vous dans **target/site/apidocs** pour la consultation.

Pour exécuter le projet, suivez les instructions suivantes : 

- se mettre à la racine du projet
- lancez la commande `mvn exec:java` 

## Architecture

Architecture **Controller-Service-Repository** :
 - **Le controllers** (dans ce projet se sont les classe **Resources**) gère les requêtes http, les réponses pour le client et fait appellent au **Service**. 
 - Le **Service** contient la logique métier comme les règles ou les calcules (ici les connection aux serveurs FTP) et fait appelle au **Repository** pour accèder aux données.
 - Le  **Repository** accède à la base de données et la manipule.
 
 gestion des erreurs : 
 
Utilisation de l'interface de **ExceptionMapper** pour attraper les erreurs et renvoyer une réponse aux client en cas d'erreur.

## Code samples

Utilisation du design pattern Singleton pour éviter de passer une instance partout : 

- FTPService 
- FTPRepository 
- UserService
- UserRepository
- Database

## Documentation OpenAPI 

la documentation est disponible dans le dossier **[docs](./docs/openapi.yaml)**

## Diagramme de base de donnée 

![](./docs/images/diagram_bdd.png)

## Diagramme de classes

![](./docs/images/diagram_class.svg)

## Démonstration 

Pour voir la vidéo [cliquez ici](https://nextcloud.univ-lille.fr/index.php/s/WbDfDWYZ7yPJNyf)

Pour voir les commandes utilisé voir [docs/cmd.txt](./docs/cmd.txt)

## Problèmes rencontrés

- décomprésser les archive zip avec les outils de base de window ne fonctionnent pas contrairement à 7-zip qui fonctionne très bien.