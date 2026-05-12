import { TestBed } from '@angular/core/testing';
import { TenantCreateFormComponent } from './tenant-create-form.component';

describe('TenantCreateFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TenantCreateFormComponent],
    }).compileComponents();
  });

  it('requires the canonical tenant fields before submit', () => {
    const fixture = TestBed.createComponent(TenantCreateFormComponent);
    const component = fixture.componentInstance;

    component['submit']();

    expect(component['form'].invalid).toBe(true);
    expect(component['form'].controls.name.touched).toBe(true);
    expect(component['form'].controls.slug.touched).toBe(true);
  });

  it('emits a normalized tenant payload and supports slug suggestion', () => {
    const fixture = TestBed.createComponent(TenantCreateFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();

    component.submitted.subscribe(submittedSpy);
    component['form'].controls.name.setValue('Alpha School');
    component['useSuggestedSlug']();
    component['form'].controls.plan.setValue('PRO');
    component['form'].controls.contactEmail.setValue('admin@alpha.com');
    component['submit']();

    expect(submittedSpy).toHaveBeenCalledWith({
      name: 'Alpha School',
      slug: 'alpha-school',
      plan: 'PRO',
      contactEmail: 'admin@alpha.com',
    });
  });
});
