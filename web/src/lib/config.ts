const override = import.meta.env.VITE_API_URL?.trim();
export const API_URL = override
  ? override.replace(/\/$/, "")
  : "http://localhost:8088";
