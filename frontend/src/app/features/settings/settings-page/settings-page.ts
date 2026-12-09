import { Component, inject, resource } from '@angular/core';
import { CategoryApi } from '../category-api';

@Component({
  imports: [],
  selector: 'app-settings-page',
  styleUrl: './settings-page.scss',
  templateUrl: './settings-page.html',
})
export class SettingsPage {
  private readonly categoryApi = inject(CategoryApi);
  protected readonly categories = resource({ loader: () => this.categoryApi.list() });
}
