export type Role = 'STUDENT' | 'TEACHER' | 'CHEF_DEPT' | 'ADMIN';

export interface User {
  id: number;
  nom: string;
  prenom: string;
  email: string;
  role: Role;
  departementId?: number;
  nbEtudiantsEncadres?: number;
}
