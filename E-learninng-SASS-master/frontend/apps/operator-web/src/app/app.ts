import { Component } from '@angular/core';
import { AppShellComponent } from '@frontend/shell';
import { createShellConfig } from '@frontend/shared-utils';
import { OPERATOR_WEB_DEFINITION } from './app.definition';

@Component({
  imports: [AppShellComponent],
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly config = createShellConfig(OPERATOR_WEB_DEFINITION);
}
