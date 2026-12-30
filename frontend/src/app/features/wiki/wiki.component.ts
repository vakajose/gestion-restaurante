import { Component, HostListener, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import {
  ButtonComponent,
  IconComponent,
  ModuleContextChipsComponent,
  ModuleContextExtension,
} from '../../shared/components/ui';
import { AuthService } from '../../core/services/auth.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { OnboardingTourService } from '../../core/services/onboarding-tour.service';
import { WIKI_AREAS, WIKI_ARTICLES, WikiArea, WikiAreaId, WikiArticle } from './wiki-articles.data';
import { WikiBlock, parseWikiMarkdown } from './wiki-markdown.parser';
import { searchWikiArticles } from './wiki-search.util';

export type WikiViewMode = 'home' | 'area' | 'article';

@Component({
  selector: 'app-wiki',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    ButtonComponent,
    IconComponent,
    ModuleContextChipsComponent,
  ],
  templateUrl: './wiki.component.html',
})
export class WikiComponent {
  private readonly authService = inject(AuthService);
  private readonly verticalProfileService = inject(VerticalProfileService);
  readonly tourService = inject(OnboardingTourService);

  readonly viewMode = signal<WikiViewMode>('home');
  readonly searchTerm = signal<string>('');
  readonly areaSearchTerm = signal<string>('');
  readonly selectedAreaId = signal<WikiAreaId | null>(null);
  readonly selectedArticleId = signal<string | null>(null);
  readonly openedFromArea = signal<boolean>(false);
  readonly expandedFaqIndex = signal<number | null>(0);
  readonly lightboxFigure = signal<{ src: string; alt: string } | null>(null);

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

  readonly starterArticles = computed<WikiArticle[]>(() =>
    this.authorizedArticles().filter((a) => a.track === 'starter')
  );

  readonly visibleAreas = computed<(WikiArea & { articleCount: number })[]>(() => {
    const activeVertical = this.verticalProfileService.profile().code;
    const articles = this.authorizedArticles();

    return WIKI_AREAS.filter(
      (area) =>
        area.verticals.includes('ALL') ||
        (activeVertical === 'RESTAURANT' && area.verticals.includes('RESTAURANT')) ||
        (activeVertical === 'GYM' && area.verticals.includes('GYM'))
    )
      .map((area) => ({
        ...area,
        articleCount: articles.filter((a) => a.areaId === area.id).length,
      }))
      .filter((area) => area.articleCount > 0);
  });

  readonly filteredArticles = computed<WikiArticle[]>(() =>
    searchWikiArticles(this.authorizedArticles(), this.searchTerm())
  );

  readonly isSearching = computed<boolean>(() => this.searchTerm().trim().length > 0);

  readonly activeArea = computed<(WikiArea & { articleCount: number }) | null>(() => {
    const id = this.selectedAreaId();
    if (!id) {
      return null;
    }
    return this.visibleAreas().find((a) => a.id === id) ?? null;
  });

  readonly areaArticles = computed<WikiArticle[]>(() => {
    const area = this.activeArea();
    if (!area) {
      return [];
    }
    const inArea = this.authorizedArticles().filter((a) => a.areaId === area.id);
    return searchWikiArticles(inArea, this.areaSearchTerm());
  });

  readonly otherAreas = computed<(WikiArea & { articleCount: number })[]>(() => {
    const currentId = this.activeArea()?.id;
    return this.visibleAreas().filter((a) => a.id !== currentId);
  });

  readonly activeArticle = computed<WikiArticle | null>(() => {
    const selectedId = this.selectedArticleId();
    if (this.isSearching()) {
      const results = this.filteredArticles();
      if (results.length === 0) {
        return null;
      }
      return results.find((a) => a.id === selectedId) ?? results[0];
    }
    if (!selectedId) {
      return null;
    }
    return this.authorizedArticles().find((a) => a.id === selectedId) ?? null;
  });

  readonly nextArticle = computed<WikiArticle | null>(() => {
    const nextId = this.activeArticle()?.nextArticleId;
    if (!nextId) {
      return null;
    }
    return this.authorizedArticles().find((a) => a.id === nextId) ?? null;
  });

  readonly parsedBlocks = computed<WikiBlock[]>(() => {
    const current = this.activeArticle();
    return current ? parseWikiMarkdown(current.markdown) : [];
  });

  readonly topbarExtension = computed<ModuleContextExtension | null>(() => {
    const mode = this.viewMode();
    if (mode === 'area') {
      const area = this.activeArea();
      if (!area) {
        return null;
      }
      const badgeText = area.articleCount === 1 ? '1 guía' : `${area.articleCount} guías`;
      return {
        backLabel: 'Volver a Centro de Ayuda',
        label: area.label,
        badge: badgeText,
        testId: 'wiki-topbar-sublevel',
      };
    }

    if (mode === 'article') {
      const article = this.activeArticle();
      if (!article) {
        return null;
      }
      const area = this.openedFromArea()
        ? this.visibleAreas().find((a) => a.id === (this.selectedAreaId() ?? article.areaId))
        : null;

      return {
        backLabel: area ? `Volver a ${area.label}` : 'Volver a Centro de Ayuda',
        label: article.shortTitle,
        badge: article.readTime,
        testId: 'wiki-topbar-sublevel',
      };
    }

    return null;
  });

  openStarterArticle(articleId: string): void {
    this.openedFromArea.set(false);
    this.selectedArticleId.set(articleId);
    this.expandedFaqIndex.set(0);
    this.viewMode.set('article');
  }

  openArea(areaId: WikiAreaId): void {
    this.selectedAreaId.set(areaId);
    this.areaSearchTerm.set('');
    this.viewMode.set('area');
  }

  openAreaArticle(articleId: string): void {
    const article = this.authorizedArticles().find((a) => a.id === articleId);
    if (article && !this.selectedAreaId()) {
      this.selectedAreaId.set(article.areaId);
    }
    this.openedFromArea.set(true);
    this.selectedArticleId.set(articleId);
    this.expandedFaqIndex.set(0);
    this.viewMode.set('article');
  }

  selectSearchResult(articleId: string): void {
    this.selectedArticleId.set(articleId);
    this.expandedFaqIndex.set(0);
  }

  openSearchResultFull(articleId: string): void {
    this.searchTerm.set('');
    this.openStarterArticle(articleId);
  }

  handleBackNavigation(): void {
    if (this.viewMode() === 'article' && this.openedFromArea() && this.selectedAreaId()) {
      this.viewMode.set('area');
      return;
    }
    this.viewMode.set('home');
    this.openedFromArea.set(false);
    this.selectedAreaId.set(null);
    this.selectedArticleId.set(null);
  }

  toggleFaq(index: number): void {
    this.expandedFaqIndex.update((current) => (current === index ? null : index));
  }

  openLightbox(figure: { src: string; alt: string }): void {
    this.lightboxFigure.set(figure);
  }

  closeLightbox(): void {
    this.lightboxFigure.set(null);
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.lightboxFigure()) {
      this.closeLightbox();
    }
  }

  openInteractiveGuide(): void {
    this.tourService.resetAndRestartTour();
  }
}
