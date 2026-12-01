/*
 * BSD-style license; for more info see http://pmd.sourceforge.net/license.html
 */

package net.sourceforge.pmd.lang.java.rule.bestpractices;

import net.sourceforge.pmd.lang.java.ast.ASTExpression;
import net.sourceforge.pmd.lang.java.ast.ASTIfStatement;
import net.sourceforge.pmd.lang.java.ast.ASTMethodCall;
import net.sourceforge.pmd.lang.java.ast.internal.JavaAstUtils;
import net.sourceforge.pmd.lang.java.rule.AbstractJavaRulechainRule;
import net.sourceforge.pmd.lang.java.types.InvocationMatcher;
import net.sourceforge.pmd.properties.PropertyDescriptor;
import net.sourceforge.pmd.properties.PropertyFactory;
import net.sourceforge.pmd.reporting.RuleContext;

public class ReplaceOptionalGetRule extends AbstractJavaRulechainRule {

    private static final PropertyDescriptor<Boolean> ALLOW_GUARDED =
            PropertyFactory.booleanProperty("allowGuarded")
                    .desc("Allow calls to Optional.get() when guarded by a matching Optional.isPresent() check")
                    .defaultValue(true)
                    .build();

    private static final InvocationMatcher OPTIONAL_GET =
            InvocationMatcher.parse("java.util.Optional#get()");
    private static final InvocationMatcher OPTIONAL_IS_PRESENT =
            InvocationMatcher.parse("java.util.Optional#isPresent()");

    public ReplaceOptionalGetRule() {
        super(ASTMethodCall.class);
        definePropertyDescriptor(ALLOW_GUARDED);
    }

    @Override
    public Object visit(ASTMethodCall node, Object data) {
        if (OPTIONAL_GET.matchesCall(node)
                && (!getProperty(ALLOW_GUARDED) || !isGuarded(node))) {
            ((RuleContext) data).addViolation(node);
        }
        return null;
    }

    private static boolean isGuarded(ASTMethodCall getCall) {
        ASTExpression getQualifier = getCall.getQualifier();
        if (getQualifier == null) {
            return false;
        }
        String qualifierText = getQualifier.getText().toString();

        for (ASTIfStatement ifStatement : getCall.ancestors(ASTIfStatement.class)) {
            if (ifStatement.getCondition().getText().toString().contains(qualifierText + ".isPresent()")) {
                return true;
            }
            for (ASTMethodCall isPresent : ifStatement.getCondition().descendants(ASTMethodCall.class)) {
                if (isPresentCheck(isPresent)
                        && isSameOptional(getQualifier, isPresent.getQualifier())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isPresentCheck(ASTMethodCall call) {
        return OPTIONAL_IS_PRESENT.matchesCall(call)
                || "isPresent".equals(call.getMethodName()) && call.getArguments().size() == 0;
    }

    private static boolean isSameOptional(ASTExpression getQualifier, ASTExpression presentQualifier) {
        return presentQualifier != null
                && (JavaAstUtils.isReferenceToSameVar(getQualifier, presentQualifier)
                || getQualifier.getText().equals(presentQualifier.getText()));
    }
}
