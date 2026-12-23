# Rapport : Keycloak en remplacement de la console geOrchestra

Synthèse du POC GSHDF-1093, décembre 2026. Détails techniques :
[README.fr.md](README.fr.md), [CHANGEMENTS.md](CHANGEMENTS.md),
[conception-groupes-organismes.md](conception-groupes-organismes.md).

## Question posée

Le chiffrage de la double authentification (2FA) dans la console (GSHDF-1066) est
conséquent : elle touche la gateway, la console et le LDAP. Le POC devait
vérifier si Keycloak, à la place de la console, apporte la 2FA et les autres
fonctions de la console avec surtout de la configuration et de l'intégration.

**Réponse courte : oui pour la 2FA et la plupart des fonctions. La délégation se
fait autrement, avec les permissions d'administration de Keycloak. Il reste deux
manques (modération des comptes en attente, e-mails de la console) et un coût de
maintenance propre (extension et console d'administration patchée).**

## Ce que le POC démontre

Une composition docker complète tourne sans console : gateway, Keycloak 26.8,
LDAP, GeoServer, GeoNetwork, datafeeder (PR
[sample-docker-composition#5](https://github.com/georchestra/sample-docker-composition/pull/5)).

| Besoin | Console aujourd'hui | Avec Keycloak (POC) |
| --- | --- | --- |
| 2FA (TOTP) | absente, développement conséquent | **natif** : obligatoire pour certains rôles (SUPERUSER, GN_EDITOR), facultative pour les autres |
| Fournisseur externe (ProConnect…) | via la gateway, organisme non déduit | **natif**, SIRET → organisme par mapper |
| Inscription, mot de passe oublié, profil | oui | **natif**, thème geOrchestra (connexion, inscription, compte) |
| Organismes | oui | groupe Keycloak « Est un organisme », code figé, un organisme par utilisateur, choisi à l'inscription puis verrouillé |
| Zone de compétence | oui, carte | oui, onglet carte dans la console d'administration, même format LDAP, même URL `/console/account/areaofcompetence` |
| Groupes de travail entre organismes | non | **oui** : mêmes groupes pour GeoNetwork, GeoServer (`ROLE_GRP_<CODE>`) et datafeeder |
| Rôles | oui, plats | oui, **rôles composites** (ex. `MFA_REQUIRED` regroupe SUPERUSER et GN_EDITOR) |
| API / QGIS pour les comptes externes | mot de passe généré pour le HTTP Basic ([georchestra#4707](https://github.com/georchestra/georchestra/pull/4707)) | **jeton Bearer** Keycloak (device flow, jetons hors ligne) ; HTTP Basic : voir ci-dessous |
| Délégation (ORGADMIN / référent) | oui | **autrement** : permissions d'administration fines de Keycloak (voir ci-dessous), non configurées dans le POC |
| Comptes en attente de modération | oui | **non couvert** |
| E-mails de la console (nouveau compte, etc.) | oui | partiel (vérification d'e-mail et réinitialisation natives) |
| LDAP | source | conservé derrière Keycloak, qui l'alimente |

Développements hors configuration (PR brouillon) :

- Keycloak : extension Java (code d'organisme, synchro LDAP, claim
  `group_roles`, zone de compétence, verrouillage de l'organisme) et patch de
  la console d'administration.
- Gateway : authentification par jeton Bearer,
  [gateway#314](https://github.com/georchestra/gateway/pull/314).
- GeoNetwork : Keycloak comme source de comptes,
  [geonetwork#366](https://github.com/georchestra/geonetwork/pull/366).
- Datafeeder : annuaire Keycloak,
  [datafeeder#247](https://github.com/georchestra/datafeeder/pull/247).
- GeoServer : aucun changement.

### Délégation

Dans la console, un délégué gère les membres de certains organismes et peut
leur attribuer certains rôles. Keycloak fait la même chose avec ses
**permissions d'administration fines** (FGAP v2, Keycloak ≥ 26.2) : on autorise
un utilisateur, un groupe ou un rôle à voir et gérer les membres d'un groupe
précis et à leur attribuer une liste de rôles. Le délégué utilise la console
d'administration Keycloak, qui ne lui montre que ce qu'il a le droit de gérer.

Pour geOrchestra : un sous-groupe ou un rôle « administrateurs » par organisme,
avec une permission sur les membres de l'organisme et les rôles délégables.
L'extension peut la créer avec l'organisme. La fonctionnalité native
« Organizations » de Keycloak est une autre voie, plus structurante. À mettre en
place et valider ; ce n'est pas un développement lourd.

### Mot de passe HTTP Basic pour les comptes externes

La console permet à un utilisateur connecté par OAuth2 (ProConnect…) de générer
un mot de passe pour le HTTP Basic (QGIS, clients WMS/WFS, scripts),
[georchestra#4707](https://github.com/georchestra/georchestra/pull/4707).

- **Avec LDAP, sans développement** : la fédération est en écriture et crée les
  comptes externes dans le LDAP à leur première connexion. L'utilisateur peut
  choisir un mot de passe depuis sa page de compte Keycloak (après
  ré-authentification par son fournisseur). Keycloak l'écrit dans le LDAP, où
  la gateway vérifie le HTTP Basic. À valider avec un vrai compte ProConnect.
- **Même comportement que la console** (mot de passe généré, affiché une seule
  fois, réservé aux comptes externes) : petite *required action* dans
  l'extension, déclenchée par `kc_action`, et un gabarit dans le thème.
- Le jeton Bearer reste la meilleure solution pour QGIS et les scripts.
- **Attention** : le HTTP Basic est vérifié dans le LDAP, sans Keycloak, donc
  **sans 2FA**. C'est déjà le cas avec la console. Il faut refuser ce mot de
  passe aux rôles soumis à la 2FA. Le mot de passe ouvre aussi le formulaire de
  connexion Keycloak (2FA conditionnelle appliquée).

## Avantages

- **Sécurité au niveau de l'état de l'art sans la développer** : 2FA (TOTP,
  WebAuthn possible), politiques de mots de passe, protection contre la force
  brute, sessions, journal des événements. Ces fonctions sont maintenues et
  auditées par une large communauté (projet CNCF, Red Hat).
- **Fédération d'identité** : ProConnect, FranceConnect, Renater, Azure AD…
  par configuration, avec déduction de l'organisme.
- **Modèle de droits plus riche** : groupes de travail transverses, rôles
  composites, une seule liste de groupes pour données et métadonnées. C'est un
  besoin récurrent que la console ne couvre pas.
- **Accès API homogène** : jetons OAuth2 pour QGIS et les scripts, y compris
  pour les comptes sans mot de passe local.
- **Moins de code geOrchestra pour la gestion des comptes** : la console (Java,
  JSP, Angular) n'est plus déployée.
- **Peu d'impact sur les applications** : GeoServer inchangé, gateway en
  configuration (hors Bearer), GeoNetwork et datafeeder avec une source de
  comptes alternative à côté de celle de la console.
- **Pas de migration de comptes** : le LDAP est conservé derrière Keycloak.

## Inconvénients et risques

- **Fonctions de la console non couvertes** : modération des comptes en
  attente, e-mails spécifiques. Il faut les développer en extension ou changer
  de pratique. La délégation passe par la console d'administration Keycloak et
  non plus par une interface dédiée.
- **Code à maintenir côté Keycloak** : l'extension et surtout le patch de la
  console d'administration (case « Est un organisme », onglet zone de
  compétence) à revérifier à chaque montée de version de Keycloak (une version
  mineure par trimestre environ, dont l'interface d'administration évolue).
- **Le LDAP ne se modifie plus en direct** : Keycloak devient
  le seul point d'entrée et écrit dans le LDAP, nativement pour les comptes et
  les rôles, par l'extension pour les organismes. Une modification faite
  directement dans le LDAP n'est reprise qu'à la synchronisation périodique de
  Keycloak, ou en relançant le job d'import pour les organismes.
- **Changement d'outil pour les administrateurs** : la console d'administration
  Keycloak est puissante mais plus technique que la console geOrchestra ; la
  formation et la documentation sont à prévoir.
- **Exploitation** : un service de plus (Keycloak et sa base PostgreSQL), à
  sauvegarder et à surveiller.
- **Migration des instances existantes** : liens de groupes GeoNetwork et
  règles datafeeder stockent des identifiants à réassocier aux identifiants
  Keycloak. Les anciennes règles « données » sur des rôles sont à refaire sur
  des groupes.
- **Décision communautaire** : la GIP « nouvelle console Spring Boot »
  ([improvement-proposals#20](https://github.com/georchestra/improvement-proposals/issues/20))
  est acceptée. Maintenir deux solutions a un coût pour la communauté.

## Reste à faire pour un usage en production

| Sujet | Piste |
| --- | --- |
| Délégation | configurer les permissions d'administration fines (FGAP v2) par organisme, créées par l'extension avec l'organisme |
| Comptes en attente | action requise ou authenticator d'approbation par un administrateur (extension) |
| E-mails | événements Keycloak → extension d'envoi, gabarits FreeMarker du thème |
| Mot de passe HTTP Basic | *required action* « générer un mot de passe » pour les comptes externes, refusée aux rôles soumis à la 2FA |
| Profils par groupe | sous-groupes `editors` / `reviewers` / `admins` → `<CODE>:GN_EDITOR`, `ROLE_GRP_<CODE>_EDITOR` |
| Migration | outil de réassociation des identifiants (GeoNetwork, datafeeder) |
| Patch console d'administration | proposer la case en amont ou passer par la configuration déclarative ; build vérifié à chaque version |
| Livraison | image `georchestra/keycloak`, intégration dans georchestra/docker et les charts Helm, documentation |
| Fusion des PR | gateway#314, geonetwork#366, datafeeder#247 |

Chiffrage : _à compléter_.

## Comparaison avec l'évolution de la console

| | Console (actuelle ou Spring Boot) + 2FA | Keycloak |
| --- | --- | --- |
| 2FA | développement conséquent (GSHDF-1066), code de sécurité maintenu par geOrchestra | configuration |
| Fournisseurs externes, groupes de travail, jetons API | à développer | natifs ou faits dans le POC |
| Délégation, modération, zone de compétence | existants | délégation par permissions Keycloak à configurer, modération à développer, zone faite |
| Habitudes des administrateurs | conservées | à changer |
| Maintenance | toute la console | extension, patch, intégration |

## Recommandation

Proposer Keycloak à la communauté comme **alternative à la console**, au choix
de chaque plateforme, plutôt que comme remplacement imposé : la console reste
adaptée aux instances simples, Keycloak répond aux besoins de 2FA, de
fournisseurs externes et de groupes de travail. Le brouillon de GIP est dans
[GIP.md](GIP.md).

**Présenter le POC au community sprint est la priorité.** La communauté vient
d'accepter la nouvelle console Spring Boot
([improvement-proposals#20](https://github.com/georchestra/improvement-proposals/issues/20))
et le dépôt `georchestra/console` a été créé. Si la piste Keycloak n'est pas
exposée maintenant, les efforts vont se disperser entre deux solutions sans
décision commune, et la GIP arrivera après les choix. Au sprint :

- faire la démo (connexion avec 2FA, ProConnect, groupes de travail, zone de
  compétence, jeton Bearer dans QGIS) ;
- montrer comment la délégation se fait dans Keycloak, ce qui manque encore
  (modération, e-mails) et le coût de maintenance (extension, console
  d'administration patchée) ;
- discuter du positionnement console / Keycloak, alternative ou remplacement, et
  de qui maintient quoi ;
- recueillir les besoins des autres plateformes (délégation, fournisseurs
  d'identité, LDAP conservé ou non) ;
- annoncer la GIP et la déposer juste après, en tenant compte des retours.

Avant d'engager le développement, configurer la délégation par les permissions
Keycloak dans le POC pour pouvoir la montrer, et chiffrer la liste ci-dessus
pour la comparer au chiffrage de la 2FA dans la console.
