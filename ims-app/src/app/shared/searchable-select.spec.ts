import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { SearchableSelect, SelectOption, normalizeText } from './searchable-select';

@Component({
  imports: [SearchableSelect, ReactiveFormsModule],
  template: `<app-searchable-select label="Supermarket" [options]="options" [formControl]="ctrl" />`,
})
class Host {
  options: SelectOption[] = [
    { id: 1, label: 'Intermarché' },
    { id: 2, label: 'Lidl' },
    { id: 3, label: 'Grand Frais' },
  ];
  ctrl = new FormControl<number | null>(null, Validators.required);
}

describe('SearchableSelect', () => {
  it('normalizes accents and case', () => {
    expect(normalizeText('Intermarché')).toBe('intermarche');
  });

  it('filters options ignoring accents and writes the chosen id to the form control', async () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const select = fixture.debugElement.children[0].componentInstance as SearchableSelect;

    select.onType('intermarche');
    expect(select.filtered().map((o) => o.label)).toEqual(['Intermarché']);

    select.onType('xyz');
    expect(select.filtered().length).toBe(0);

    select.onType('LID');
    expect(select.filtered().map((o) => o.id)).toEqual([2]);

    select.onClosed(); // not an exact match -> nothing selected, text cleared
    expect(fixture.componentInstance.ctrl.value).toBeNull();
    expect(select.text()).toBe('');

    select.onType('Lidl');
    select.onClosed(); // exact match is accepted
    expect(fixture.componentInstance.ctrl.value).toBe(2);
    expect(select.text()).toBe('Lidl');
  });

  it('shows the label of a value written by the form', () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    fixture.componentInstance.ctrl.setValue(3);
    const select = fixture.debugElement.children[0].componentInstance as SearchableSelect;
    expect(select.text()).toBe('Grand Frais');
  });
});
