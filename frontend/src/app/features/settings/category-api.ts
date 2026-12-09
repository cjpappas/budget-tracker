import { inject, Injectable, Service } from '@angular/core';
import { Api } from '../../api/api';
import { listCategory } from '../../api/functions';

@Injectable({ providedIn: 'root' })
export class CategoryApi {
  private readonly api = inject(Api);

  list() {
    return this.api.invoke(listCategory);
  }
}
