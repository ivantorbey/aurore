# Aurore

Réveil et minuteur pour **Pixel 8 + Pixel Watch 3**. La montre vibre de plus en plus fort ; pour l'arrêter, une seule voie : un défi sur le téléphone.

- **Téléphone** (`phone/`) : planning par jour de la semaine, minuteur (25 min par défaut), défis, phrases motivantes, surveillance de la montre.
- **Montre** (`wear/`) : relais minimal. Elle vibre, sonne en cas de rupture et n'a aucun bouton d'arrêt.
- **Partagé** (`shared/`) : protocole de messages, séquence de vibration, sonnerie.

## Fonctionnement

| Situation | Montre | Téléphone |
|---|---|---|
| Réveil ou fin du minuteur | Vibration progressive : 10 s / 20 s, montée sur environ 2 min | Notification discrète seulement |
| Connexion perdue pendant l'alerte | Sonne 30 s (plus de battement de cœur depuis 30 s) | Sonne 30 s, puis mode de secours |
| Montre injoignable dès le départ | — | Mode de secours : écran allumé, vibration, sonnerie au bout d'1 min en option |
| Défi réussi | Arrêt (STOP renvoyé jusqu'à accusé de réception) | Arrêt |
| Téléphone planté | S'arrête seule au bout de 15 min | — |

**Défi** : dans Réglages → « Pour arrêter l'alerte », on coche les étapes voulues (au moins une). Elles s'enchaînent toujours dans cet ordre, pour le réveil comme pour le minuteur :

1. **Marche** : 30 pas, téléphone en main. « Je bloque » (ou l'absence de podomètre) remplace la marche par une question facile.
2. **Question facile**.
3. **Question moins facile**.
4. **Question perso** (développement perso) : Oui / Plutôt oui / Non, réponse enregistrée dans l'historique.

Par défaut : marche, question facile, question perso. En cas de mauvaise réponse, une nouvelle question du même niveau s'affiche.

Le défi ne s'affiche jamais par-dessus l'écran verrouillé : il faut déverrouiller le téléphone.

Les contenus sont modifiables sans toucher au code, dans `phone/src/main/assets/` : `questions_faciles.json`, `questions_exigeantes.json`, `reflexives.json` et `phrases.json`.

## Build

Il n'y a pas de Java système sur le Mac : utiliser le JBR d'Android Studio.

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

```bash
./gradlew test :phone:assembleDebug :wear:assembleDebug
```

## Signature (important)

Le Data Layer de Wear OS ne relie que deux apps ayant **le même `applicationId`** (`com.ivantorbey.aurore`) **et la même clé de signature**. Il ne faut donc jamais mélanger une montre en version debug et un téléphone en version release.

- Clé : `~/.android-keys/aurore-release.jks` et `aurore-keystore.properties`, à ne jamais régénérer : Obtainium refuserait les mises à jour.
- En local : `keystore.properties` à la racine (ignoré par git).
- En CI : secrets GitHub `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Publier une version

```bash
git tag v0.1.0 && git push origin v0.1.0
```

GitHub Actions lance les tests, puis construit et signe `aurore-phone-X.Y.Z.apk` et `aurore-wear-X.Y.Z.apk`, vérifie qu'ils ont la même signature et les attache à la Release.

**Téléphone** : dans Obtainium, ajouter l'URL du dépôt et filtrer les APK sur `aurore-phone`.

## Installer sur la Pixel Watch 3 (une fois, puis à chaque changement de protocole)

1. Sur la montre : *Paramètres > Système > À propos > Versions*, toucher 7 fois *Numéro de build* pour activer les options pour les développeurs.
2. *Paramètres > Options pour les développeurs* : activer **Débogage ADB** puis **Déboguer via Wi-Fi**. La montre et le Mac doivent être sur le même réseau Wi-Fi.
3. *Débogage sans fil > Associer un nouvel appareil* : la montre affiche une adresse `IP:port` et un code.
4. Sur le Mac :

   ```bash
   adb pair IP:PORT_ASSOCIATION
   ```

   ```bash
   adb connect IP:PORT_DEBOGAGE
   ```

   ```bash
   adb -s IP:PORT_DEBOGAGE install -r aurore-wear-X.Y.Z.apk
   ```

5. Désactiver le débogage Wi-Fi ensuite : il consomme beaucoup de batterie.

La montre change rarement : elle ne dépend que de `shared/AuroreProtocol.kt`.

## Tester sans attendre (builds debug uniquement)

Déclencher un réveil sur le téléphone :

```bash
adb shell am broadcast -n com.ivantorbey.aurore/.alarm.AlarmReceiver -a com.ivantorbey.aurore.TEST
```

Lancer l'alerte sur la montre sans téléphone. Au bout de 30 s sans battement de cœur, elle sonne :

```bash
adb shell am start-foreground-service -n com.ivantorbey.aurore/.wear.WatchAlertService -a com.ivantorbey.aurore.wear.ALERT
```

L'arrêter :

```bash
adb shell am startservice -n com.ivantorbey.aurore/.wear.WatchAlertService -a com.ivantorbey.aurore.wear.STOP
```

## Premier lancement

L'écran d'accueil demande les autorisations :

- notifications ;
- alarmes exactes ;
- écran plein écran (mode de secours) ;
- exemption d'optimisation de la batterie ;
- activité physique (comptage de pas).

Ensuite, dans *Réglages* :

- **Tester la montre** : courte vibration avec accusé de réception ;
- **Réveil de test** : un réveil complet dans 1 minute ;
- **Pas simulés** : ajoute un bouton « +5 pas » pour tester la marche sans bouger.
