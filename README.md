# Cahier de pâtisserie

Application Android personnelle. GitHub fabrique l'APK tout seul à chaque modification.

## Récupérer l'application
1. Onglet **Actions** : attendre la pastille verte.
2. Page du dépôt, rubrique **Releases** : télécharger `CahierPatisserie.apk` sur le téléphone et l'ouvrir.

## Si l'onglet Actions est vide
Le dossier `.github` n'a pas été envoyé. Cliquer sur **Add file > Create new file**, donner le nom
`.github/workflows/apk.yml`, y coller le contenu de `secours-apk.yml.txt`, puis **Commit changes**.

## À savoir
- Garder ce dépôt en **privé** : il contient la clé qui signe l'application (`app/cle-perso.p12`).
- Ne pas supprimer cette clé : sans elle, une mise à jour obligerait à désinstaller l'application, donc à perdre les recettes.
- Polices Lora et Source Sans 3, licence SIL Open Font License 1.1.
