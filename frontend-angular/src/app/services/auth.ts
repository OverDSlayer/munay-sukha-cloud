import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  isLoggedIn(): boolean {
    return true;
  }

  getUserName(): string {
    return 'Cliente Munay';
  }

  getUsername(): string {
    return 'Cliente Munay';
  }

  getUserRole(): string {
    return 'ROLE_CLIENTE';
  }

  getToken(): string {
    return 'guest-mode';
  }

  login(_credentials?: any): Observable<any> {
    return of({ token: 'guest-mode' });
  }

  register(_data?: any): Observable<any> {
    return of({ message: 'OK' });
  }

  logout(): void {
  }
}
