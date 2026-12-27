package polaris.messages.outgoing.camera;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class CameraPriceComposer extends MessageComposer {
    public final int credits;
    public final int points;
    public final int pointsType;

    private final int purchaseCurrency;
    private final int publishCurrency;

    /** The third value is what publishing costs; it kept its old name for plugins. Both currencies are duckets. */
    public CameraPriceComposer(int credits, int points, int pointsType) {
        this(credits, points, pointsType, 0, 0);
    }

    public CameraPriceComposer(int credits, int points, int pointsType, int purchaseCurrency, int publishCurrency) {
        this.credits = credits;
        this.points = points;
        this.pointsType = pointsType;
        this.purchaseCurrency = purchaseCurrency;
        this.publishCurrency = publishCurrency;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.CameraPriceComposer);
        this.response.appendInt(this.credits);
        this.response.appendInt(this.points);
        this.response.appendInt(this.pointsType);
        this.response.appendInt(this.purchaseCurrency);
        this.response.appendInt(this.publishCurrency);
        return this.response;
    }

    public int getCredits() {
        return credits;
    }

    public int getPoints() {
        return points;
    }

    public int getPointsType() {
        return pointsType;
    }

    public int getPurchaseCurrency() {
        return this.purchaseCurrency;
    }

    public int getPublishCurrency() {
        return this.publishCurrency;
    }
}
