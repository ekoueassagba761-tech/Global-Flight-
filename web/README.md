# Global Flight Tracking — Web & PWA

Dossier autonome du site Web / Progressive Web App (**PWA**) pour **Global Flight Tracking**, prêt pour **Firebase Hosting** tout en conservant l’application Android intacte.

## Déploiement rapide sur Firebase Hosting

1. Vérifiez que la Firebase CLI est connectée à votre projet Firebase :
   ```bash
   firebase login
   firebase deploy --only hosting
   ```
   Sur Firebase Hosting, `/__/firebase/init.json` configure automatiquement l’authentification Firebase et Firestore (`ai-studio-android-globalfl-178c49f3-6163-4f9f-843a-b49b0d110787`) sans aucune clé codée en dur.

2. En cas d’hébergement hors Firebase Hosting (GitHub Pages, Cloudflare Pages, Netlify, Vercel) :
   - Copiez `web/firebase-config.example.js` vers `web/firebase-config.js` et renseignez les clés Web publiques de votre projet Firebase.
   - Ne commitez jamais de clés secrètes privées.
