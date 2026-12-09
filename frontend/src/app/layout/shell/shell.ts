import { Component } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatSidenavModule,
    MatToolbarModule,
    MatListModule,
    MatIconModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly navItems = [
    { path: 'dashboard', label: 'Dashboard', icon: 'dashboard' },
    { path: 'transactions', label: 'Transactions', icon: 'receipt_long' },
    { path: 'review', label: 'Review queue', icon: 'fact_check' },
    { path: 'import', label: 'Import', icon: 'upload_file' },
    { path: 'rules', label: 'Rules', icon: 'rule' },
    { path: 'budgets', label: 'Budgets', icon: 'savings' },
    { path: 'reports', label: 'Reports', icon: 'bar_chart' },
    { path: 'settings', label: 'Settings', icon: 'settings' },
  ];
}
