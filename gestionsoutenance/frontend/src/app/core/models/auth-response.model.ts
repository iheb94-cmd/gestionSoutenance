import { Role } from './user.model';

export interface AuthResponse {
  token: string;
  role: Role;
  userId: number;
  expiresIn: number; // seconds (86400 = 24h)
}
