import { Component, OnDestroy, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { RoleService, UserRole } from '../../services/role.service';
import { Subscription } from 'rxjs';

@Component({
  selector: 'app-header',
  standalone: false,
  templateUrl: './header.html',
  styleUrls: ['./header.scss']
})
export class Header implements OnInit, OnDestroy {

  currentRole: UserRole | null = null;
  private sub?: Subscription;

  constructor(
    private roleService: RoleService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.sub = this.roleService.role$.subscribe(role => {
      this.currentRole = role;
    });
  }

    get isAdmin(): boolean {
        return this.currentRole === 'ADMIN';
    }

    goAdmin(): void {
        this.router.navigate(['/admin']);
    }

  ngOnDestroy(): void {
    this.sub?.unsubscribe();
  }

  goHome(): void {
    this.router.navigate(['/']);
  }

  goImages(): void {
    this.router.navigate(['/images']);
  }

  changeRole(): void {
    this.router.navigate(['/']);
  }
}
