import { Component } from "@angular/core";


@Component({
    selector: "app-esoccer-analysis",
    imports: [],
    templateUrl: "./esoccer-analysis.component.html",
    styleUrl: "./esoccer-analysis.component.css"
})
export class EsoccerAnalysisComponent {
  title = "eSoccer Analysis";
  prediction: any = null;
}