export type UserRole = "USER" | "MODERATOR" | "ADMIN";

export type AccountStatus = "ACTIVE" | "DEACTIVATED" | "SUSPENDED" | "ANONYMIZED";

export interface UserSummary {
  id: number;
  fullName: string | null;
  email: string;
  role: UserRole;
  accountStatus: AccountStatus;
  emailVerifiedAt: string | null;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  password: string;
}
