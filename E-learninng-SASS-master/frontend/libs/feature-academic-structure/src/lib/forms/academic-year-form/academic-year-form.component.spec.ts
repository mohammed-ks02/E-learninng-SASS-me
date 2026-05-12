import { TestBed } from '@angular/core/testing';
import { AcademicYearFormComponent } from './academic-year-form.component';

describe('AcademicYearFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AcademicYearFormComponent],
    }).compileComponents();
  });

  it('validates the date range before submit', () => {
    const fixture = TestBed.createComponent(AcademicYearFormComponent);
    const component = fixture.componentInstance;

    component['form'].controls.name.setValue('2026 / 2027');
    component['form'].controls.startDate.setValue('2027-06-30');
    component['form'].controls.endDate.setValue('2026-09-01');
    component['submit']();

    expect(component['form'].hasError('invalidDateRange')).toBe(true);
  });

  it('emits a typed create payload when the form is valid', () => {
    const fixture = TestBed.createComponent(AcademicYearFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();
    component.submitted.subscribe(submittedSpy);

    component['form'].setValue({
      name: '2026 / 2027',
      startDate: '2026-09-01',
      endDate: '2027-06-30',
      active: true,
    });
    component['submit']();

    expect(submittedSpy).toHaveBeenCalledWith({
      name: '2026 / 2027',
      startDate: '2026-09-01',
      endDate: '2027-06-30',
      active: true,
    });
  });
});
