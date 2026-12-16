import { BasePage } from './BasePage';

export class TouringAndSafetyPage extends BasePage {
  async openRoute(route: string) {
    await this.goto(route);
  }
}
