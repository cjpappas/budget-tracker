import { Component, inject, resource } from '@angular/core';
import { CategoryApi } from '../category-api';
import { Api } from '../../../api/api';
import { getAccount } from '../../../api/functions';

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
