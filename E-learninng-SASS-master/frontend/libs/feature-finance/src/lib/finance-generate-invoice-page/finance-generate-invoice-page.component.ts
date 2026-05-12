import { Component, inject, output } from '@angular/core';
import { PanelStateNoticeComponent, SurfacePanelComponent } from '@frontend/ui';
import { FinanceFacade } from '../finance.facade';
import {
  FinanceInvoiceRecord,
  GenerateFinanceInvoicePayload,
} from '../finance.models';
import { GenerateInvoiceFormComponent } from '../generate-invoice-form/generate-invoice-form.component';

@Component({
  selector: 'lib-finance-generate-invoice-page',
  imports: [
    GenerateInvoiceFormComponent,
    PanelStateNoticeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './finance-generate-invoice-page.component.html',
  styleUrl: './finance-generate-invoice-page.component.css',
})
export class FinanceGenerateInvoicePageComponent {
  private readonly facade = inject(FinanceFacade);

  readonly invoiceGenerated = output<FinanceInvoiceRecord>();
  readonly vm = this.facade.vm;

  protected async generateInvoice(
    payload: GenerateFinanceInvoicePayload,
  ): Promise<void> {
    const invoice = await this.facade.generateInvoice(payload);

    if (invoice) {
      this.invoiceGenerated.emit(invoice);
    }
  }
}
