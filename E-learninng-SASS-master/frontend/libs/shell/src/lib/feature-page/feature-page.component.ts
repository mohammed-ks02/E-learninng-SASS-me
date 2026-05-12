import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { map } from 'rxjs';
import {
  EMPTY_FEATURE_PAGE_DATA,
  FeaturePageData,
} from '@frontend/shared-models';
import { InfoPanelComponent, StatCardComponent } from '@frontend/ui';

@Component({
  selector: 'lib-feature-page',
  imports: [InfoPanelComponent, StatCardComponent],
  templateUrl: './feature-page.component.html',
  styleUrl: './feature-page.component.css',
})
export class FeaturePageComponent {
  private readonly route = inject(ActivatedRoute);

  readonly page = toSignal(
    this.route.data.pipe(map((data) => data['page'] as FeaturePageData)),
    {
      initialValue: EMPTY_FEATURE_PAGE_DATA,
    },
  );
}
