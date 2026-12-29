import { Component, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ButtonComponent, IconComponent, PageWrapperComponent } from '../../shared/components/ui';
import { AuthService } from '../../core/services/auth.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { OnboardingTourService } from '../../core/services/onboarding-tour.service';
import { WIKI_ARTICLES, WikiArticle } from './wiki-articles.data';
import { WikiBlock, parseWikiMarkdown } from './wiki-markdown.parser';

@Component({
  selector: 'app-wiki',
  standalone: true,
  imports: [CommonModule, FormsModule, PageWrapperComponent, ButtonComponent, IconComponent],
  templateUrl: './wiki.component.html',
})
export class WikiComponent {
  private readonly authService = inject(AuthService);
  private readonly verticalProfileService = inject(VerticalProfileService);
  readonly tourService = inject(OnboardingTourService);

  readonly searchTerm = signal<string>('');
  readonly selectedCategory = signal<string>('TODAS');
  readonly selectedArticleId = signal<string>(WIKI_ARTICLES[0].id);

  readonly authorizedArticles = computed<WikiArticle[]>(() => {
    const activeVertical = this.verticalProfileService.profile().code;
    return WIKI_ARTICLES.filter((article) => {
      const verticalMatch =
        article.verticals.includes('ALL') ||
        (activeVertical === 'RESTAURANT' && article.verticals.includes('RESTAURANT')) ||
        (activeVertical === 'GYM' && article.verticals.includes('GYM'));
      if (!verticalMatch) {
        return false;
      }

      const hasPerms = article.permissions && article.permissions.length > 0;
      const hasAnyPerms = article.anyPermissions && article.anyPermissions.length > 0;
      if (!hasPerms && !hasAnyPerms) {
        return true;
      }

      if (hasPerms && !article.permissions!.every((p) => this.authService.hasPermission(p))) {
        return false;
      }
      if (hasAnyPerms && !this.authService.hasPrivilege(article.anyPermissions!)) {
        return false;
      }
      return true;
    });
  });

  readonly categories = computed<string[]>(() => {
    const unique = Array.from(new Set(this.authorizedArticles().map((a) => a.category)));
    return ['TODAS', ...unique];
  });

  readonly filteredArticles = computed<WikiArticle[]>(() => {
    const term = this.searchTerm().trim().toLowerCase();
    const category = this.selectedCategory();

    return this.authorizedArticles().filter((article) => {
      if (category !== 'TODAS' && article.category !== category) {
        return false;
      }
      if (!term) {
        return true;
      }
      return (
        article.title.toLowerCase().includes(term) ||
        article.summary.toLowerCase().includes(term) ||
        article.category.toLowerCase().includes(term) ||
        article.tags.some((t) => t.toLowerCase().includes(term)) ||
        article.markdown.toLowerCase().includes(term)
      );
    });
  });

  readonly activeArticle = computed<WikiArticle | null>(() => {
    const visible = this.filteredArticles();
    if (visible.length === 0) {
      return null;
    }
    return visible.find((a) => a.id === this.selectedArticleId()) ?? visible[0];
  });

  readonly parsedBlocks = computed<WikiBlock[]>(() => {
    const current = this.activeArticle();
    return current ? parseWikiMarkdown(current.markdown) : [];
  });

  selectArticle(articleId: string): void {
    this.selectedArticleId.set(articleId);
  }

  selectCategory(category: string): void {
    this.selectedCategory.set(category);
  }

  openInteractiveGuide(): void {
    this.tourService.resetAndRestartTour();
  }
}
