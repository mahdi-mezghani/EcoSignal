package ecosignal.corba;

public class ReferenceServiceImpl extends ReferenceServicePOA {

    @Override
    public String[] getObservationCategories() {
        return new String[] {
                "WASTE_ACCUMULATION",
                "WATER_LEAKAGE",
                "WATER_POLLUTION",
                "AIR_POLLUTION",
                "PUBLIC_INFRASTRUCTURE",
                "DRAINAGE_PROBLEM"
        };
    }
}
