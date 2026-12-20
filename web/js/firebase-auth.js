export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-globalfl-178c49f3-6163-4f9f-843a-b49b0d110787";

const FIREBASE_CDN_BASE = "https://www.gstatic.com/firebasejs/11.1.0";

export class FirebaseWebClient {
  constructor() {
    this.ready = false;
    this.configured = false;
    this.auth = null;
    this.db = null;
    this.sdk = null;
    this.user = null;
    this.profile = null;
  }

  async resolveConfig() {
    if (window.GLOBAL_FLIGHT_FIREBASE_CONFIG?.apiKey && window.GLOBAL_FLIGHT_FIREBASE_CONFIG?.projectId) {
      return window.GLOBAL_FLIGHT_FIREBASE_CONFIG;
    }
    try {
      const res = await fetch("/__/firebase/init.json");
      if (res.ok) {
        const cfg = await res.json();
        if (cfg?.apiKey && cfg?.projectId) return cfg;
      }
    } catch {
      // Not running on Firebase Hosting
    }
    return null;
  }

  async init(onAuthChanged) {
    const config = await this.resolveConfig();
    if (!config) {
      this.ready = true;
      this.configured = false;
      onAuthChanged({ status: "not_configured", user: null, profile: null });
      return;
    }

    const [appMod, authMod, fsMod] = await Promise.all([
      import(`${FIREBASE_CDN_BASE}/firebase-app.js`),
      import(`${FIREBASE_CDN_BASE}/firebase-auth.js`),
      import(`${FIREBASE_CDN_BASE}/firebase-firestore.js`)
    ]);

    const app = appMod.getApps().length ? appMod.getApp() : appMod.initializeApp(config);
    this.auth = authMod.getAuth(app);
    this.db = fsMod.getFirestore(app, FIRESTORE_DATABASE_ID);
    this.sdk = { authMod, fsMod };
    this.configured = true;
    this.ready = true;

    authMod.onAuthStateChanged(this.auth, async (user) => {
      this.user = user;
      if (!user) {
        this.profile = null;
        onAuthChanged({ status: "unauthenticated", user: null, profile: null });
        return;
      }
      if (!user.emailVerified) {
        this.profile = null;
        onAuthChanged({ status: "verification_required", user, profile: null });
        return;
      }
      try {
        const profile = await this.loadUserProfile(user.uid);
        this.profile = profile;
        onAuthChanged({ status: "authenticated", user, profile });
      } catch {
        onAuthChanged({ status: "authenticated", user, profile: null });
      }
    });
  }

  async signInEmail(email, password) {
    const cred = await this.sdk.authMod.signInWithEmailAndPassword(this.auth, email.trim(), password);
    await cred.user.reload();
    return cred.user;
  }

  async registerEmail({ fullName, username, email, password }) {
    const cleanUsername = username.trim().toLowerCase();
    const cred = await this.sdk.authMod.createUserWithEmailAndPassword(this.auth, email.trim(), password);
    await this.sdk.authMod.updateProfile(cred.user, { displayName: fullName.trim() });

    const { doc, writeBatch, serverTimestamp } = this.sdk.fsMod;
    const batch = writeBatch(this.db);
    const userRef = doc(this.db, "users", cred.user.uid);
    const usernameRef = doc(this.db, "usernames", cleanUsername);

    batch.set(usernameRef, {
      username: cleanUsername,
      userId: cred.user.uid,
      createdAt: serverTimestamp()
    });
    batch.set(userRef, {
      userId: cred.user.uid,
      displayName: fullName.trim(),
      username: cleanUsername,
      phoneNumber: "",
      accountRole: "USER",
      callsign: `GF-${cleanUsername.slice(0, 6).toUpperCase()}`,
      role: "SPOTTER",
      homeAirport: "",
      preferredHubId: "global",
      bio: "",
      preferredUnitSystem: "AVIATION",
      termsAcceptedAt: serverTimestamp(),
      spotterLogCount: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    await batch.commit();
    await this.sdk.authMod.sendEmailVerification(cred.user);
    return cred.user;
  }

  async signInGoogle() {
    const provider = new this.sdk.authMod.GoogleAuthProvider();
    const result = await this.sdk.authMod.signInWithPopup(this.auth, provider);
    return result.user;
  }

  async sendPasswordReset(email) {
    await this.sdk.authMod.sendPasswordResetEmail(this.auth, email.trim());
  }

  async resendVerification() {
    if (this.auth?.currentUser) {
      await this.sdk.authMod.sendEmailVerification(this.auth.currentUser);
    }
  }

  async reloadUser() {
    if (this.auth?.currentUser) {
      await this.auth.currentUser.reload();
      return this.auth.currentUser;
    }
    return null;
  }

  async signOut() {
    if (this.auth) {
      await this.sdk.authMod.signOut(this.auth);
    }
  }

  async loadUserProfile(uid) {
    const { doc, getDoc } = this.sdk.fsMod;
    const snap = await getDoc(doc(this.db, "users", uid));
    return snap.exists() ? snap.data() : null;
  }

  async saveUserProfile(uid, updates) {
    const { doc, setDoc, serverTimestamp } = this.sdk.fsMod;
    const payload = {
      userId: uid,
      displayName: String(updates.displayName || "Aviator").trim().slice(0, 60),
      callsign: String(updates.callsign || "GF-WEB").trim().toUpperCase().slice(0, 20),
      role: updates.role || "SPOTTER",
      homeAirport: String(updates.homeAirport || "").trim().toUpperCase().slice(0, 8),
      preferredHubId: updates.preferredHubId || "global",
      bio: String(updates.bio || "").trim().slice(0, 240),
      preferredUnitSystem: updates.preferredUnitSystem || "AVIATION",
      updatedAt: serverTimestamp()
    };
    await setDoc(doc(this.db, "users", uid), payload, { merge: true });
    this.profile = { ...(this.profile || {}), ...payload };
    return this.profile;
  }
}
