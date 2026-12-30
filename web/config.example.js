/*
 * Copy this file to config.js and populate values from your Firebase Console
 * (same project as app/google-services.json) and AdSense/GPT account.
 * Never commit real private keys or secrets to public repositories.
 */
window.TOOLVERSE_FIREBASE_CONFIG = {
  apiKey: "",
  authDomain: "",
  projectId: "",
  storageBucket: "",
  messagingSenderId: "",
  appId: ""
};

window.TOOLVERSE_ADS_CONFIG = {
  provider: "adsense", // "adsense" | "gpt"
  clientId: "",        // e.g., "ca-pub-XXXXXXXXXXXXXXXX"
  slotId: "",          // e.g., "1234567890"
  gptUnitPath: ""      // e.g., "/1234567/toolverse_explore_banner"
};
