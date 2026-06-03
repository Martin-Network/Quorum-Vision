import { Component } from '@angular/core';
import {Router} from '@angular/router';
import {RoleService, UserRole} from '../../services/role.service';

@Component({
  selector: 'app-home',
  standalone: false,
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {

  constructor(
    private roleService: RoleService,
    private router: Router
  ) {}

  selectRole(role: UserRole): void {
    this.roleService.setRole(role);
    this.router.navigate(['/images']);  }
}

